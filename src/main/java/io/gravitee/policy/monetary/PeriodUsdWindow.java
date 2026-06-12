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

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.WeekFields;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory USD spend per key, summed for the current UTC calendar period (day, ISO week, or month).
 * Amounts are stored in micro-dollars (1 USD = 1_000_000 µ$).
 */
final class PeriodUsdWindow {

  enum Period {
    DAILY,
    WEEKLY,
    MONTHLY,
  }

  private static final ConcurrentHashMap<String, Deque<long[]>> BUCKETS =
    new ConcurrentHashMap<>();
  private static final ConcurrentHashMap<String, Object> LOCKS =
    new ConcurrentHashMap<>();

  private PeriodUsdWindow() {}

  static Period parsePeriod(String raw) {
    if (raw == null || raw.isBlank()) {
      return Period.DAILY;
    }
    return switch (raw.trim().toLowerCase()) {
      case "weekly", "week" -> Period.WEEKLY;
      case "monthly", "month" -> Period.MONTHLY;
      default -> Period.DAILY;
    };
  }

  static long sumMicroUsdInPeriod(String key, long nowMillis, Period period) {
    final Object lock = LOCKS.computeIfAbsent(key, k -> new Object());
    synchronized (lock) {
      Deque<long[]> dq = BUCKETS.computeIfAbsent(key, k -> new ArrayDeque<>());
      pruneToPeriod(dq, nowMillis, period);
      long sum = 0L;
      for (long[] p : dq) {
        sum += p[1];
      }
      return sum;
    }
  }

  static void addUsd(String key, long nowMillis, double usd, Period period) {
    if (usd <= 0.0d) {
      return;
    }
    long micro = (long) Math.min(
      Long.MAX_VALUE,
      Math.max(1L, Math.round(usd * 1_000_000.0d))
    );
    addMicroUsd(key, nowMillis, micro, period);
  }

  static void addMicroUsd(
    String key,
    long nowMillis,
    long amountMicroUsd,
    Period period
  ) {
    if (amountMicroUsd <= 0L) {
      return;
    }
    final Object lock = LOCKS.computeIfAbsent(key, k -> new Object());
    synchronized (lock) {
      Deque<long[]> dq = BUCKETS.computeIfAbsent(key, k -> new ArrayDeque<>());
      pruneToPeriod(dq, nowMillis, period);
      dq.addLast(new long[] { nowMillis, amountMicroUsd });
    }
  }

  static long startOfPeriodMillis(long nowMillis, Period period) {
    var zdt = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC);
    return switch (period) {
      case DAILY -> zdt
        .toLocalDate()
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli();
      case WEEKLY -> zdt
        .toLocalDate()
        .with(WeekFields.of(Locale.US).dayOfWeek(), 1)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli();
      case MONTHLY -> zdt
        .toLocalDate()
        .withDayOfMonth(1)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli();
    };
  }

  private static void pruneToPeriod(
    Deque<long[]> dq,
    long nowMillis,
    Period period
  ) {
    long start = startOfPeriodMillis(nowMillis, period);
    while (!dq.isEmpty() && dq.peekFirst()[0] < start) {
      dq.removeFirst();
    }
  }
}
