/*
 * Copyright 2024 EPAM Systems.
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests for UserLanguageUtil class.
 */
class UserLanguageUtilTest {

  private static final String DEFAULT_LANGUAGE = "en";
  private static final Set<String> SUPPORTED_LANGUAGES = Set.of(DEFAULT_LANGUAGE, "fr");

  private final UserLanguageUtil userLanguageUtil = new UserLanguageUtil(DEFAULT_LANGUAGE,
      SUPPORTED_LANGUAGES);

  @Test
  @DisplayName("Test get preferred language when the first language is supported")
  void testGetPreferredLanguageFirstLanguageSupported() {
    var locales = List.of(new Locale(DEFAULT_LANGUAGE, "US"), new Locale("fr", "FR"));
    assertThat(userLanguageUtil.findPreferredLanguage(locales)).isEqualTo(DEFAULT_LANGUAGE);
  }

  @Test
  @DisplayName("Test get preferred language when the last language is supported")
  void testGetPreferredLanguageLastLanguageSupported() {
    var locales = List.of(new Locale("de", "DE"), new Locale("fr", "FR"));
    assertThat(userLanguageUtil.findPreferredLanguage(locales)).isEqualTo("fr");
  }

  @Test
  @DisplayName("Test get preferred language when no language is supported")
  void testGetPreferredLanguageNoLanguageSupported() {
    var locales = List.of(new Locale("es", "ES"), new Locale("de", "DE"));
    assertThat(userLanguageUtil.findPreferredLanguage(locales)).isEqualTo(DEFAULT_LANGUAGE);
  }

  @Test
  @DisplayName("Test get preferred language with an empty list of locales")
  void testGetPreferredLanguageEmptyList() {
    var locales = new ArrayList<Locale>();
    assertThat(userLanguageUtil.findPreferredLanguage(locales)).isEqualTo(DEFAULT_LANGUAGE);
  }
}