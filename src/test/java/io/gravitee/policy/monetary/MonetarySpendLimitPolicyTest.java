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

import static org.assertj.core.api.Assertions.assertThat;

import io.gravitee.policy.monetary.configuration.MonetarySpendLimitPolicyConfiguration;
import org.junit.jupiter.api.Test;

class MonetarySpendLimitPolicyTest {

  @Test
  void limitMessageUsesPeriodSpecificText() {
    MonetarySpendLimitPolicyConfiguration cfg =
      new MonetarySpendLimitPolicyConfiguration();
    cfg.setDailyLimitMessage("daily-msg");
    cfg.setWeeklyLimitMessage("weekly-msg");
    cfg.setMonthlyLimitMessage("monthly-msg");

    assertThat(
      MonetarySpendLimitPolicy.limitMessage(cfg, PeriodUsdWindow.Period.DAILY)
    )
      .isEqualTo("daily-msg");
    assertThat(
      MonetarySpendLimitPolicy.limitMessage(cfg, PeriodUsdWindow.Period.WEEKLY)
    )
      .isEqualTo("weekly-msg");
    assertThat(
      MonetarySpendLimitPolicy.limitMessage(cfg, PeriodUsdWindow.Period.MONTHLY)
    )
      .isEqualTo("monthly-msg");
  }

  @Test
  void limiterKeyIncludesSubjectPeriodAndBudget() {
    assertThat(
      MonetarySpendLimitPolicy.limiterKey(
        "team-a",
        PeriodUsdWindow.Period.WEEKLY,
        5_000_000L
      )
    )
      .isEqualTo("monetary-spend|team-a|WEEKLY|5000000");
  }
}
