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

import com.epam.digital.data.platform.bpms.client.exception.BadRequestException;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.exception.ResponseCode;
import java.util.Set;
import org.springframework.data.domain.Sort;

final class DelegationListParameters {
  private static final Set<String> SORT_FIELDS = Set.of(
      "id", "organizationId", "version", "createdAt", "updatedAt");

  private DelegationListParameters() {
  }

  static void validatePagination(String[] pages, String[] sizes) {
    validateInteger(pages, 0);
    validateInteger(sizes, 1);
  }

  static void validateSort(Sort sort) {
    if (sort.stream().anyMatch(order -> !SORT_FIELDS.contains(order.getProperty()))) {
      throw new BadRequestException(SystemErrorDto.builder().code(ResponseCode.BAD_REQUEST).build());
    }
  }

  private static void validateInteger(String[] values, int minimum) {
    if (values == null) {
      return;
    }
    for (String value : values) {
      try {
        if (Integer.parseInt(value) < minimum) {
          throw new NumberFormatException();
        }
      } catch (NumberFormatException ex) {
        throw new BadRequestException(SystemErrorDto.builder().code(ResponseCode.BAD_REQUEST).build());
      }
    }
  }
}
