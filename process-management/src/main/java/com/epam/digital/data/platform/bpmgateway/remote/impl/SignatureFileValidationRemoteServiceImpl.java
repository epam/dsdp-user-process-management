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

import com.epam.digital.data.platform.bpmgateway.client.DigitalSignatureServiceClient;
import com.epam.digital.data.platform.bpmgateway.exception.SignatureValidationException;
import com.epam.digital.data.platform.bpmgateway.model.request.ValidateSignatureRequest;
import com.epam.digital.data.platform.bpmgateway.model.response.ValidateSignatureResponse;
import com.epam.digital.data.platform.bpmgateway.remote.SignatureFileValidationRemoteService;
import com.epam.digital.data.platform.dso.api.dto.ErrorDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SignatureFileValidationRemoteServiceImpl
    implements SignatureFileValidationRemoteService {

  private final DigitalSignatureServiceClient digitalSignatureServiceClient;

  @Override
  public void validateSignatureFile(@NonNull String signatureFileId) {
    log.debug("Validating signature file with ID: {}", signatureFileId);

    var request = ValidateSignatureRequest.builder()
        .signatureFileId(signatureFileId)
        .build();

    ValidateSignatureResponse response = digitalSignatureServiceClient.validateSignature(request);

    if (!response.isValid()) {
      var error = response.getError();
      log.error("Signature file validation failed. Code: {}, Message: {}",
          error.getCode(), error.getMessage());

      var errorDto = new ErrorDto();
      errorDto.setCode(error.getCode());
      errorDto.setMessage(error.getMessage());

      throw new SignatureValidationException(errorDto);
    }

    log.debug("Signature file validated successfully.");
  }
}
