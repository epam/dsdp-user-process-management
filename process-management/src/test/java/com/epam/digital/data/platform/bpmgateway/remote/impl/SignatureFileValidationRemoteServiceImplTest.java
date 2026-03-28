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

package com.epam.digital.data.platform.bpmgateway.remote.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.epam.digital.data.platform.bpmgateway.client.DigitalSignatureServiceClient;
import com.epam.digital.data.platform.bpmgateway.exception.SignatureValidationException;
import com.epam.digital.data.platform.bpmgateway.model.request.ValidateSignatureRequest;
import com.epam.digital.data.platform.bpmgateway.model.response.ValidateSignatureResponse;

@ExtendWith(MockitoExtension.class)
class SignatureFileValidationRemoteServiceImplTest {

  @Mock
  private DigitalSignatureServiceClient digitalSignatureServiceClient;

  @InjectMocks
  private SignatureFileValidationRemoteServiceImpl signatureFileValidationRemoteService;

  private static final String SIGNATURE_FILE_ID = "test-signature-file-id";

  @Test
  @DisplayName("Should successfully validate signature file")
  void validateSignatureFile_ValidSignature_Success() {
    // Given
    ValidateSignatureResponse successResponse = ValidateSignatureResponse.builder()
        .valid(true)
        .build();

    when(digitalSignatureServiceClient.validateSignature(any(ValidateSignatureRequest.class)))
        .thenReturn(successResponse);

    // When
    signatureFileValidationRemoteService.validateSignatureFile(SIGNATURE_FILE_ID);

    // Then
    verify(digitalSignatureServiceClient).validateSignature(any(ValidateSignatureRequest.class));
  }

  @Test
  @DisplayName("Should throw SignatureValidationException when signature is invalid")
  void validateSignatureFile_InvalidSignature_ThrowsException() {
    // Given
    String errorCode = "INVALID_SIGNATURE";
    String errorMessage = "Signature verification failed";

    ValidateSignatureResponse failureResponse = ValidateSignatureResponse.builder()
        .valid(false)
        .error(new ValidateSignatureResponse.SignatureValidationError(errorCode, errorMessage))
        .build();

    when(digitalSignatureServiceClient.validateSignature(any(ValidateSignatureRequest.class)))
        .thenReturn(failureResponse);

    // When
    Throwable thrown = catchThrowable(() ->
        signatureFileValidationRemoteService.validateSignatureFile(SIGNATURE_FILE_ID));

    // Then
    assertThat(thrown)
        .isInstanceOf(SignatureValidationException.class);

    SignatureValidationException exception = (SignatureValidationException) thrown;
    assertThat(exception.getErrorDto().getCode()).isEqualTo(errorCode);
    assertThat(exception.getErrorDto().getMessage()).isEqualTo(errorMessage);
  }

  @Test
  @DisplayName("Should send correct request to digital signature service")
  void validateSignatureFile_SendsCorrectRequest() {
    // Given
    ValidateSignatureResponse successResponse = ValidateSignatureResponse.builder()
        .valid(true)
        .build();

    when(digitalSignatureServiceClient.validateSignature(any(ValidateSignatureRequest.class)))
        .thenReturn(successResponse);

    // When
    signatureFileValidationRemoteService.validateSignatureFile(SIGNATURE_FILE_ID);

    // Then
    verify(digitalSignatureServiceClient).validateSignature(
        ValidateSignatureRequest.builder()
            .signatureFileId(SIGNATURE_FILE_ID)
            .build()
    );
  }

  @Test
  @DisplayName("Should throw exception when signature file has expired certificate")
  void validateSignatureFile_ExpiredCertificate_ThrowsException() {
    // Given
    String errorCode = "CERTIFICATE_EXPIRED";
    String errorMessage = "Certificate has expired";

    ValidateSignatureResponse failureResponse = ValidateSignatureResponse.builder()
        .valid(false)
        .error(new ValidateSignatureResponse.SignatureValidationError(errorCode, errorMessage))
        .build();

    when(digitalSignatureServiceClient.validateSignature(any(ValidateSignatureRequest.class)))
        .thenReturn(failureResponse);

    // When
    Throwable thrown = catchThrowable(() ->
        signatureFileValidationRemoteService.validateSignatureFile(SIGNATURE_FILE_ID));

    // Then
    assertThat(thrown)
        .isInstanceOf(SignatureValidationException.class);

    SignatureValidationException exception = (SignatureValidationException) thrown;
    assertThat(exception.getErrorDto().getCode()).isEqualTo(errorCode);
    assertThat(exception.getErrorDto().getMessage()).isEqualTo(errorMessage);
  }

  @Test
  @DisplayName("Should throw exception when signature file format is invalid")
  void validateSignatureFile_InvalidFormat_ThrowsException() {
    // Given
    String errorCode = "INVALID_FORMAT";
    String errorMessage = "Invalid signature file format";

    ValidateSignatureResponse failureResponse = ValidateSignatureResponse.builder()
        .valid(false)
        .error(new ValidateSignatureResponse.SignatureValidationError(errorCode, errorMessage))
        .build();

    when(digitalSignatureServiceClient.validateSignature(any(ValidateSignatureRequest.class)))
        .thenReturn(failureResponse);

    // When
    Throwable thrown = catchThrowable(() ->
        signatureFileValidationRemoteService.validateSignatureFile(SIGNATURE_FILE_ID));

    // Then
    assertThat(thrown)
        .isInstanceOf(SignatureValidationException.class);

    SignatureValidationException exception = (SignatureValidationException) thrown;
    assertThat(exception.getErrorDto().getCode()).isEqualTo(errorCode);
    assertThat(exception.getErrorDto().getMessage()).isEqualTo(errorMessage);
  }
}
