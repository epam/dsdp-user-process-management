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

package com.epam.digital.data.platform.bpmgateway.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Value;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateSignatureResponse {

  private boolean valid;
  private SignatureValidationError error;

  public static ValidateSignatureResponse success() {
    return ValidateSignatureResponse.builder()
        .valid(true)
        .build();
  }

  public static ValidateSignatureResponse failure(String code, String message) {
    return ValidateSignatureResponse.builder()
        .valid(false)
        .error(new SignatureValidationError(code, message))
        .build();
  }

  @Value
  public static class SignatureValidationError {

    String code;
    String message;
  }
}
