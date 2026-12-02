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

package com.epam.digital.data.platform.bpmgateway.remote.impl;

import com.epam.digital.data.platform.bpmgateway.exception.SignatureValidationException;
import com.epam.digital.data.platform.bpmgateway.remote.DigitalSignatureRemoteService;
import com.epam.digital.data.platform.dso.api.dto.Subject;
import com.epam.digital.data.platform.dso.api.dto.VerificationRequestDto;
import com.epam.digital.data.platform.dso.api.dto.VerifySubjectRequestDto;
import com.epam.digital.data.platform.dso.client.DigitalSignatureClient;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@RequiredArgsConstructor
public class DsoDigitalSignatureRemoteServiceImpl implements DigitalSignatureRemoteService {

  private final DigitalSignatureClient digitalSignatureClient;
  private final JsonMapper jsonMapper;

  @Override
  public void verifyOfficerFormData(@NonNull FormDataDto formData) {
    log.debug("Verifying officer signed form data.");

    var signature = formData.getSignature();
    var data = serializeFormData(formData.getData());
    var requestDto = new VerificationRequestDto(signature, data);

    var verifyResponseDto = digitalSignatureClient.verifyOfficer(formData.getAccessToken(), requestDto);

    if (!verifyResponseDto.isValid()) {
      throw new SignatureValidationException(verifyResponseDto.getError());
    }
    log.debug("Officer signed form data verified.");
  }

  @Override
  public void verifyCitizenFormData(@NonNull Set<Subject> signatureValidationPack,
      @NonNull FormDataDto formData) {
    log.debug("Verifying citizen signed form data.");

    var allowedSubjects = getAllowedSubjects(signatureValidationPack);
    var signature = formData.getSignature();
    var data = serializeFormData(formData.getData());
    var requestDto = new VerifySubjectRequestDto(allowedSubjects, signature, data);

    var verifyResponseDto = digitalSignatureClient.verifyCitizen(formData.getAccessToken(), requestDto);

    if (!verifyResponseDto.isValid()) {
      throw new SignatureValidationException(verifyResponseDto.getError());
    }
    log.debug("Citizen signed form data verified.");
  }

  private <T> String serializeFormData(T formData) {
    try {
      return jsonMapper.writeValueAsString(formData);
    } catch (JacksonException e) {
      throw new IllegalArgumentException("Couldn't serialize form data", e);
    }
  }

  private List<Subject> getAllowedSubjects(Set<Subject> signatureValidationPack) {
    return signatureValidationPack.isEmpty()
        ? List.of(Subject.INDIVIDUAL)
        : new ArrayList<>(signatureValidationPack);
  }
}
