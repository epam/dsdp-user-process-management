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

import com.fasterxml.uuid.Generators;
import org.springframework.stereotype.Component;

/**
 * Resolves the Keycloak {@code preferred_username} of a delegated employee
 * without making a Keycloak Admin API call.
 *
 * <p>The username is computed using the same UUID v5 formula that
 * {@code keycloak-digital-login-plugins} applies at employee login time:
 * {@code UUID_v5("fin::organizationId::hasStamp")}. Because an employee account exists
 * with exactly one value of {@code hasStamp} (either {@code true} or {@code false},
 * never both), {@link #resolve} first tries the director's own {@code hasStamp},
 * then retries with the inverted flag if the supplier returns an empty result.
 */
@Component
public class EmployeeUsernameResolver {

  private static final String SEPARATOR = "::";

  /**
   * Computes the employee Keycloak username for the given {@code hasStamp} value.
   *
   * @param pin      employee PIN (personal identification number)
   * @param organizationId     company organization ID (from the director's JWT)
   * @param hasStamp {@code hasStamp} flag to use in the computation
   * @return UUID v5 string that is the employee's Keycloak {@code preferred_username}
   */
  public String compute(String pin, String organizationId, boolean hasStamp) {
    var raw = blankable(pin) + SEPARATOR + blankable(organizationId) + SEPARATOR + hasStamp;
    return Generators.nameBasedGenerator().generate(raw).toString();
  }

  private static String blankable(String s) {
    return s == null ? "" : s;
  }
}
