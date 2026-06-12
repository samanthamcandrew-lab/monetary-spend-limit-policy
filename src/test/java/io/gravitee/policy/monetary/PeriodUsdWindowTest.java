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

import org.junit.jupiter.api.Test;

class PeriodUsdWindowTest {

  @Test
  void sumsWithinUtcDayAndPrunesPreviousDay() {
    String key = "test-daily";
    long day1 = PeriodUsdWindow.startOfPeriodMillis(
      1_700_000_000_000L,
      PeriodUsdWindow.Period.DAILY
    );
    PeriodUsdWindow.addUsd(
      key,
      day1 + 1000L,
      1.0d,
      PeriodUsdWindow.Period.DAILY
    );
    assertThat(
      PeriodUsdWindow.sumMicroUsdInPeriod(
        key,
        day1 + 2000L,
        PeriodUsdWindow.Period.DAILY
      )
    )
      .isEqualTo(1_000_000L);

    long nextDay = day1 + 86_400_000L;
    assertThat(
      PeriodUsdWindow.sumMicroUsdInPeriod(
        key,
        nextDay,
        PeriodUsdWindow.Period.DAILY
      )
    )
      .isZero();
  }

  @Test
  void parsesPeriodAliases() {
    assertThat(PeriodUsdWindow.parsePeriod("weekly"))
      .isEqualTo(PeriodUsdWindow.Period.WEEKLY);
    assertThat(PeriodUsdWindow.parsePeriod("MONTH"))
      .isEqualTo(PeriodUsdWindow.Period.MONTHLY);
  }
}
