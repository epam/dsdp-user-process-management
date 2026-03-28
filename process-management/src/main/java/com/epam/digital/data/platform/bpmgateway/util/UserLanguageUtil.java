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

import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * This class provides utility methods for handling user language preferences.
 */
@Component
@RequiredArgsConstructor
public class UserLanguageUtil {

  @Value("${global.language}")
  private final String defaultLanguage;
  @Value("${global.supported-languages}")
  private final Set<String> supportedLanguages;

  /**
   * Searches for the preferred language in the given list of locales.
   * Iterates through each locale in the list and checks if the language
   * is supported. If a supported language is found, it is returned.
   * If no supported language is found, the default language is returned.
   *
   * @param locales the list of locales to search
   * @return the preferred language as a string
   */
  public String findPreferredLanguage(List<Locale> locales) {
    return locales.stream()
        .map(Locale::getLanguage)
        .filter(supportedLanguages::contains)
        .findFirst()
        .orElse(defaultLanguage);
  }
}
