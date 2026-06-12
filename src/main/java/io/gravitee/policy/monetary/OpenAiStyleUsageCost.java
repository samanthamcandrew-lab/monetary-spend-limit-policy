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

import io.gravitee.gateway.api.buffer.Buffer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class OpenAiStyleUsageCost {

  private static final Pattern PROMPT = Pattern.compile(
    "\"prompt_tokens\"\\s*:\\s*([0-9]+)",
    Pattern.CASE_INSENSITIVE
  );
  private static final Pattern COMPLETION = Pattern.compile(
    "\"completion_tokens\"\\s*:\\s*([0-9]+)",
    Pattern.CASE_INSENSITIVE
  );
  private static final Pattern TOTAL = Pattern.compile(
    "\"total_tokens\"\\s*:\\s*([0-9]+)",
    Pattern.CASE_INSENSITIVE
  );

  private OpenAiStyleUsageCost() {}

  static double usdFromResponseBody(
    Buffer body,
    double inPerMillionUsd,
    double outPerMillionUsd
  ) {
    if (body == null || body.length() == 0) {
      return 0.0d;
    }
    return usdFromResponseString(
      body.toString(),
      inPerMillionUsd,
      outPerMillionUsd
    );
  }

  static double usdFromResponseString(
    String s,
    double inPerMillionUsd,
    double outPerMillionUsd
  ) {
    if (s == null || s.isEmpty()) {
      return 0.0d;
    }
    Matcher p = PROMPT.matcher(s);
    Matcher c = COMPLETION.matcher(s);
    if (p.find() && c.find()) {
      long pt = Long.parseLong(p.group(1));
      long ct = Long.parseLong(c.group(1));
      return (pt * inPerMillionUsd + ct * outPerMillionUsd) / 1_000_000.0d;
    }
    Matcher t = TOTAL.matcher(s);
    if (t.find()) {
      long total = Long.parseLong(t.group(1));
      return total * (inPerMillionUsd + outPerMillionUsd) / 2.0d / 1_000_000.0d;
    }
    return 0.0d;
  }
}
