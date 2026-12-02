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

package com.epam.digital.data.platform.bpmgateway.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class CompletedStepTest {

  private static final String NAME = "_meta_pollMaxDelay";

  static Iterable<Arguments> values() {
    return List.of(
        Arguments.of("Integer", 2000, 2000L),
        Arguments.of("Long", 0L, 0L),
        Arguments.of("String", "1500", 1500L),
        Arguments.of("String", " 1500 ", 1500L),
        Arguments.of("String", "soon", null),
        Arguments.of("String", "1.5", null),
        Arguments.of("Boolean", true, null),
        Arguments.of("Null", null, null));
  }

  @ParameterizedTest(name = "{0} {1} reads as {2}")
  @MethodSource("values")
  void getLongVariable_readsNumbersAndNumericText(String type, Object value, Long expected) {
    var variables = new HashMap<String, CompletedStep.Variable>();
    variables.put(NAME, new CompletedStep.Variable(type, value));

    assertThat(new CompletedStep("app-1", false, variables).getLongVariable(NAME)).isEqualTo(expected);
  }

  @Test
  void getLongVariable_readsAbsentVariableAsNull() {
    assertThat(new CompletedStep("app-1", false, Map.of()).getLongVariable(NAME)).isNull();
    assertThat(new CompletedStep("app-1", false, null).getLongVariable(NAME)).isNull();
  }
}
