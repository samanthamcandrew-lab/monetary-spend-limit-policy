/*
 * Copyright © 2015 The Gravitee team (http://gravitee.io)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.gravitee.policy.monetary;

import io.gravitee.gateway.reactive.api.ExecutionFailure;
import io.gravitee.gateway.reactive.api.context.HttpExecutionContext;
import io.gravitee.gateway.reactive.api.policy.Policy;
import io.gravitee.policy.monetary.configuration.MonetarySpendLimitPolicyConfiguration;
import io.gravitee.policy.monetary.v3.MonetarySpendLimitPolicyV3;
import io.reactivex.rxjava3.core.Completable;
import lombok.extern.slf4j.Slf4j;

/**
 * V4 policy: resolve a spend subject via EL (client id, group id, etc.), track USD spend in-memory
 * per gateway node for a daily / weekly / monthly window, and block further calls when the cap is
 * reached with a configurable message.
 * <p>
 * Add to both <b>request</b> and <b>response</b> phases on LLM proxy chat flows. Request checks the
 * current period spend; response records OpenAI-style {@code usage} cost using configured prices.
 */
@Slf4j
public class MonetarySpendLimitPolicy
  extends MonetarySpendLimitPolicyV3
  implements Policy {

  static final String INT_SUBJECT =
    "io.gravitee.policy.monetary-spend-limit.subject";
  static final String INT_ALLOWED =
    "io.gravitee.policy.monetary-spend-limit.allowed";

  static final String HEADER_LIMIT_STATUS = "X-Monetary-Spend-Limit";

  public MonetarySpendLimitPolicy(
    MonetarySpendLimitPolicyConfiguration configuration
  ) {
    super(configuration);
  }

  @Override
  public String id() {
    return "monetary-spend-limit";
  }

  @Override
  public Completable onRequest(HttpExecutionContext ctx) {
    return Completable.defer(() -> {
      MonetarySpendLimitPolicyConfiguration cfg = configuration;
      String expression = cfg.getSubjectExpression();
      return ctx
        .getTemplateEngine()
        .eval(expression, String.class)
        .defaultIfEmpty("")
        .flatMapCompletable(subject -> {
          String trimmed = nvl(subject).trim();
          if (trimmed.isEmpty()) {
            log.debug(
              "Monetary spend limit: subject EL '{}' resolved empty; skipping limit check",
              expression
            );
            ctx.setInternalAttribute(INT_ALLOWED, Boolean.FALSE);
            return Completable.complete();
          }
          long now = System.currentTimeMillis();
          PeriodUsdWindow.Period period = PeriodUsdWindow.parsePeriod(
            cfg.getBudgetPeriod()
          );
          long budgetMicro = toBudgetMicro(cfg.getBudgetAmountUsd());
          String wkey = limiterKey(trimmed, period, budgetMicro);
          long sum = PeriodUsdWindow.sumMicroUsdInPeriod(wkey, now, period);
          if (sum >= budgetMicro) {
            ctx.setInternalAttribute(INT_ALLOWED, Boolean.FALSE);
            ctx.response().headers().set(HEADER_LIMIT_STATUS, "exceeded");
            String message = limitMessage(cfg, period);
            log.debug(
              "Monetary spend limit exceeded: subject={} period={} sumMicro={} budgetMicro={}",
              trimmed,
              period,
              sum,
              budgetMicro
            );
            return ctx.interruptWith(
              new ExecutionFailure(cfg.getLimitExceededStatusCode())
                .message(message)
            );
          }
          ctx.setInternalAttribute(INT_SUBJECT, trimmed);
          ctx.setInternalAttribute(INT_ALLOWED, Boolean.TRUE);
          ctx.response().headers().set(HEADER_LIMIT_STATUS, "ok");
          return Completable.complete();
        })
        .onErrorResumeNext(error -> {
          log.warn(
            "Monetary spend limit: failed to evaluate subject EL '{}': {}",
            expression,
            error.getMessage()
          );
          ctx.setInternalAttribute(INT_ALLOWED, Boolean.FALSE);
          return Completable.complete();
        });
    });
  }

  @Override
  public Completable onResponse(HttpExecutionContext ctx) {
    return Completable.defer(() -> {
      if (!allowed(ctx)) {
        return Completable.complete();
      }
      Object subjectObj = ctx.getInternalAttribute(INT_SUBJECT);
      if (subjectObj == null) {
        return Completable.complete();
      }
      String subject = String.valueOf(subjectObj).trim();
      if (subject.isEmpty()) {
        return Completable.complete();
      }
      MonetarySpendLimitPolicyConfiguration cfg = configuration;
      PeriodUsdWindow.Period period = PeriodUsdWindow.parsePeriod(
        cfg.getBudgetPeriod()
      );
      long budgetMicro = toBudgetMicro(cfg.getBudgetAmountUsd());
      String wkey = limiterKey(subject, period, budgetMicro);
      long now = System.currentTimeMillis();
      double inP = cfg.getInputPricePerMillionTokens();
      double outP = cfg.getOutputPricePerMillionTokens();
      return ctx
        .response()
        .bodyOrEmpty()
        .flatMapCompletable(body -> {
          double usd = OpenAiStyleUsageCost.usdFromResponseBody(
            body,
            inP,
            outP
          );
          if (usd > 0.0d) {
            PeriodUsdWindow.addUsd(wkey, now, usd, period);
            log.debug(
              "Monetary spend limit: charged ${} for subject={} period={}",
              usd,
              subject,
              period
            );
          }
          return Completable.complete();
        });
    });
  }

  private static boolean allowed(HttpExecutionContext ctx) {
    Object o = ctx.getInternalAttribute(INT_ALLOWED);
    return o instanceof Boolean && (Boolean) o;
  }

  static String limitMessage(
    MonetarySpendLimitPolicyConfiguration cfg,
    PeriodUsdWindow.Period period
  ) {
    return switch (period) {
      case WEEKLY -> cfg.getWeeklyLimitMessage();
      case MONTHLY -> cfg.getMonthlyLimitMessage();
      default -> cfg.getDailyLimitMessage();
    };
  }

  static String limiterKey(
    String subject,
    PeriodUsdWindow.Period period,
    long budgetMicro
  ) {
    return (
      "monetary-spend|" + nvl(subject) + "|" + period.name() + "|" + budgetMicro
    );
  }

  static long toBudgetMicro(double usd) {
    if (usd <= 0.0d) {
      return 0L;
    }
    return (long) Math.min(
      Long.MAX_VALUE,
      Math.max(1L, Math.round(usd * 1_000_000.0d))
    );
  }

  private static String nvl(String s) {
    return s == null ? "" : s;
  }
}
