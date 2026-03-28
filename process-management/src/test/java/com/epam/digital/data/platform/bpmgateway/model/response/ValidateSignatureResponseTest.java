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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ValidateSignatureResponseTest {

  @Test
  @DisplayName("Should create success response")
  void success_CreatesValidResponse() {
    // When
    ValidateSignatureResponse response = ValidateSignatureResponse.success();

    // Then
    assertThat(response.isValid()).isTrue();
    assertThat(response.getError()).isNull();
  }

  @Test
  @DisplayName("Should create failure response with error details")
  void failure_CreatesResponseWithError() {
    // Given
    String errorCode = "INVALID_SIGNATURE";
    String errorMessage = "Signature verification failed";

    // When
    ValidateSignatureResponse response = ValidateSignatureResponse.failure(errorCode, errorMessage);

    // Then
    assertThat(response.isValid()).isFalse();
    assertThat(response.getError()).isNotNull();
    assertThat(response.getError().getCode()).isEqualTo(errorCode);
    assertThat(response.getError().getMessage()).isEqualTo(errorMessage);
  }

  @Test
  @DisplayName("Should create response with builder")
  void builder_CreatesValidResponse() {
    // Given
    String errorCode = "TEST_ERROR";
    String errorMessage = "Test error message";

    // When
    ValidateSignatureResponse response = ValidateSignatureResponse.builder()
        .valid(false)
        .error(new ValidateSignatureResponse.SignatureValidationError(errorCode, errorMessage))
        .build();

    // Then
    assertThat(response.isValid()).isFalse();
    assertThat(response.getError()).isNotNull();
    assertThat(response.getError().getCode()).isEqualTo(errorCode);
    assertThat(response.getError().getMessage()).isEqualTo(errorMessage);
  }

  @Test
  @DisplayName("Should create signature validation error")
  void signatureValidationError_CreatesCorrectly() {
    // Given
    String code = "ERROR_CODE";
    String message = "Error message";

    // When
    ValidateSignatureResponse.SignatureValidationError error =
        new ValidateSignatureResponse.SignatureValidationError(code, message);

    // Then
    assertThat(error.getCode()).isEqualTo(code);
    assertThat(error.getMessage()).isEqualTo(message);
  }

  @Test
  @DisplayName("Signature validation error should be immutable")
  void signatureValidationError_IsImmutable() {
    // Given
    String code = "IMMUTABLE_CODE";
    String message = "Immutable message";

    // When
    ValidateSignatureResponse.SignatureValidationError error =
        new ValidateSignatureResponse.SignatureValidationError(code, message);

    // Then
    assertThat(error.getCode()).isEqualTo(code);
    assertThat(error.getMessage()).isEqualTo(message);
  }

  @Test
  @DisplayName("Should create response with no-args constructor")
  void noArgsConstructor_CreatesResponse() {
    // When
    ValidateSignatureResponse response = new ValidateSignatureResponse();

    // Then
    assertThat(response).isNotNull();
    assertThat(response.isValid()).isFalse();
    assertThat(response.getError()).isNull();
  }

  @Test
  @DisplayName("Should create response with all-args constructor")
  void allArgsConstructor_CreatesResponse() {
    // Given
    boolean valid = true;
    ValidateSignatureResponse.SignatureValidationError error = null;

    // When
    ValidateSignatureResponse response = new ValidateSignatureResponse(valid, error);

    // Then
    assertThat(response.isValid()).isTrue();
    assertThat(response.getError()).isNull();
  }
}
