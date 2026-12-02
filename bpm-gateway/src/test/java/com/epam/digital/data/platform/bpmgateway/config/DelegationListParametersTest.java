/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.epam.digital.data.platform.bpmgateway.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatNoException;
import com.epam.digital.data.platform.bpms.client.exception.BadRequestException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class DelegationListParametersTest {
  @ParameterizedTest
  @ValueSource(strings = {"abc", "-1", "2147483648", ""})
  void rejectsInvalidPage(String value) {
    assertThatThrownBy(() -> DelegationListParameters.validatePagination(new String[]{value}, null))
      .isInstanceOf(BadRequestException.class);
  }

  @ParameterizedTest
  @ValueSource(strings = {"abc", "-1", "0", "2147483648", ""})
  void rejectsInvalidSize(String value) {
    assertThatThrownBy(() -> DelegationListParameters.validatePagination(null, new String[]{value}))
      .isInstanceOf(BadRequestException.class);
  }

  @ParameterizedTest
  @ValueSource(strings = {"notAField", "test", "employee.pin"})
  void rejectsInvalidSort(String value) {
    assertThatThrownBy(() -> DelegationListParameters.validateSort(Sort.by(value)))
      .isInstanceOf(BadRequestException.class);
  }

  @Test
  void acceptsDefaultsAndMultipleSorts() {
    assertThatNoException().isThrownBy(() -> DelegationListParameters.validateSort(Sort.unsorted()));
    assertThatNoException().isThrownBy(() -> DelegationListParameters.validateSort(
      Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("createdAt"))));
    assertThatNoException().isThrownBy(() -> DelegationListParameters.validatePagination(null, null));
    assertThatNoException().isThrownBy(() -> DelegationListParameters.validatePagination(
      new String[]{"0"}, new String[]{"10"}));
  }
}
