/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.bpmgateway.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EmployeeUsernameResolverTest {

  private static final String PIN = "1234567890";
  private static final String ORGANIZATION_ID = "9876543210";

  private final EmployeeUsernameResolver resolver = new EmployeeUsernameResolver();

  @Test
  @DisplayName("compute returns a valid UUID string")
  void compute_returnsValidUuidFormat() {
    var result = resolver.compute(PIN, ORGANIZATION_ID, true);

    assertThat(result).matches(
        "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
  }

  @Test
  @DisplayName("compute is deterministic — same inputs always produce the same username")
  void compute_isDeterministic() {
    var first  = resolver.compute(PIN, ORGANIZATION_ID, true);
    var second = resolver.compute(PIN, ORGANIZATION_ID, true);

    assertThat(first).isEqualTo(second);
  }

  @Test
  @DisplayName("compute produces different usernames when hasStamp differs")
  void compute_differentResults_whenHasStampDiffers() {
    var withStamp    = resolver.compute(PIN, ORGANIZATION_ID, true);
    var withoutStamp = resolver.compute(PIN, ORGANIZATION_ID, false);

    assertThat(withStamp).isNotEqualTo(withoutStamp);
  }

  @Test
  @DisplayName("compute produces different usernames for different PINs")
  void compute_differentResults_whenFinDiffers() {
    var first  = resolver.compute("1111111111", ORGANIZATION_ID, true);
    var second = resolver.compute("2222222222", ORGANIZATION_ID, true);

    assertThat(first).isNotEqualTo(second);
  }

  @Test
  @DisplayName("compute produces different usernames for different organization IDs")
  void compute_differentResults_whenOrganizationIdDiffers() {
    var first  = resolver.compute(PIN, "1111111111", true);
    var second = resolver.compute(PIN, "2222222222", true);

    assertThat(first).isNotEqualTo(second);
  }

  @Test
  @DisplayName("compute treats null PIN as empty string — does not throw")
  void compute_nullFin_treatedAsEmpty() {
    var withNull  = resolver.compute(null, ORGANIZATION_ID, true);
    var withEmpty = resolver.compute("", ORGANIZATION_ID, true);

    assertThat(withNull).isEqualTo(withEmpty);
  }

  @Test
  @DisplayName("compute treats null organization ID as empty string — does not throw")
  void compute_nullOrganizationId_treatedAsEmpty() {
    var withNull  = resolver.compute(PIN, null, true);
    var withEmpty = resolver.compute(PIN, "", true);

    assertThat(withNull).isEqualTo(withEmpty);
  }

  @Test
  @DisplayName("compute treats both null PIN and organization ID as empty strings — does not throw")
  void compute_nullFinAndOrganizationId_treatedAsEmpty() {
    var withNulls  = resolver.compute(null, null, false);
    var withEmpties = resolver.compute("", "", false);

    assertThat(withNulls).isEqualTo(withEmpties);
  }
}
