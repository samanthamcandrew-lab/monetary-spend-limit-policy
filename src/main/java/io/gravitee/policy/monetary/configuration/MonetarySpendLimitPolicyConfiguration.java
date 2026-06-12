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
package io.gravitee.policy.monetary.configuration;

import io.gravitee.policy.api.PolicyConfiguration;

public class MonetarySpendLimitPolicyConfiguration
  implements PolicyConfiguration {

  /**
   * EL expression evaluated to a string subject id (e.g. client or group).
   * Examples: {@code {#context.attributes['client_id']}}, {@code {#context.attributes['group_id']}}.
   */
  private String subjectExpression = "{#context.attributes['client_id']}";

  /** daily | weekly | monthly */
  private String budgetPeriod = "daily";

  /** Maximum USD spend allowed in the selected period for each resolved subject. */
  private double budgetAmountUsd = 10.0d;

  private String dailyLimitMessage =
    "You have reached your daily limit, please reach out to your manager.";

  private String weeklyLimitMessage =
    "You have reached your weekly limit, please reach out to your manager.";

  private String monthlyLimitMessage =
    "You have reached your monthly limit, please reach out to your manager.";

  /** Per-million token prices used to derive USD from OpenAI-style {@code usage} on the response. */
  private double inputPricePerMillionTokens = 0.4d;

  private double outputPricePerMillionTokens = 0.8d;

  /** HTTP status when the cap is exceeded (default 429). */
  private int limitExceededStatusCode = 429;

  public String getSubjectExpression() {
    return (subjectExpression == null || subjectExpression.isBlank())
      ? "{#context.attributes['client_id']}"
      : subjectExpression.trim();
  }

  public void setSubjectExpression(String subjectExpression) {
    this.subjectExpression = subjectExpression;
  }

  public String getBudgetPeriod() {
    return (budgetPeriod == null || budgetPeriod.isBlank())
      ? "daily"
      : budgetPeriod.trim();
  }

  public void setBudgetPeriod(String budgetPeriod) {
    this.budgetPeriod = budgetPeriod;
  }

  public double getBudgetAmountUsd() {
    return budgetAmountUsd < 0.0d ? 0.0d : budgetAmountUsd;
  }

  public void setBudgetAmountUsd(double budgetAmountUsd) {
    this.budgetAmountUsd = budgetAmountUsd;
  }

  public String getDailyLimitMessage() {
    return (dailyLimitMessage == null || dailyLimitMessage.isBlank())
      ? "You have reached your daily limit, please reach out to your manager."
      : dailyLimitMessage;
  }

  public void setDailyLimitMessage(String dailyLimitMessage) {
    this.dailyLimitMessage = dailyLimitMessage;
  }

  public String getWeeklyLimitMessage() {
    return (weeklyLimitMessage == null || weeklyLimitMessage.isBlank())
      ? "You have reached your weekly limit, please reach out to your manager."
      : weeklyLimitMessage;
  }

  public void setWeeklyLimitMessage(String weeklyLimitMessage) {
    this.weeklyLimitMessage = weeklyLimitMessage;
  }

  public String getMonthlyLimitMessage() {
    return (monthlyLimitMessage == null || monthlyLimitMessage.isBlank())
      ? "You have reached your monthly limit, please reach out to your manager."
      : monthlyLimitMessage;
  }

  public void setMonthlyLimitMessage(String monthlyLimitMessage) {
    this.monthlyLimitMessage = monthlyLimitMessage;
  }

  public double getInputPricePerMillionTokens() {
    return inputPricePerMillionTokens < 0.0d
      ? 0.0d
      : inputPricePerMillionTokens;
  }

  public void setInputPricePerMillionTokens(double inputPricePerMillionTokens) {
    this.inputPricePerMillionTokens = inputPricePerMillionTokens;
  }

  public double getOutputPricePerMillionTokens() {
    return outputPricePerMillionTokens < 0.0d
      ? 0.0d
      : outputPricePerMillionTokens;
  }

  public void setOutputPricePerMillionTokens(
    double outputPricePerMillionTokens
  ) {
    this.outputPricePerMillionTokens = outputPricePerMillionTokens;
  }

  public int getLimitExceededStatusCode() {
    if (limitExceededStatusCode < 400 || limitExceededStatusCode > 599) {
      return 429;
    }
    return limitExceededStatusCode;
  }

  public void setLimitExceededStatusCode(int limitExceededStatusCode) {
    this.limitExceededStatusCode = limitExceededStatusCode;
  }
}
