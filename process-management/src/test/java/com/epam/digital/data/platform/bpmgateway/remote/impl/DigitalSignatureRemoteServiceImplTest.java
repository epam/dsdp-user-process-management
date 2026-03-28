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
import com.epam.digital.data.platform.dso.api.dto.ErrorDto;
import com.epam.digital.data.platform.dso.api.dto.Subject;
import com.epam.digital.data.platform.dso.api.dto.VerificationRequestDto;
import com.epam.digital.data.platform.dso.api.dto.VerificationResponseDto;
import com.epam.digital.data.platform.dso.api.dto.VerifySubjectRequestDto;
import com.epam.digital.data.platform.dso.api.dto.VerifySubjectResponseDto;
import com.epam.digital.data.platform.dso.client.DigitalSignatureRestClient;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DigitalSignatureRemoteServiceImplTest {
  @Mock
  private DigitalSignatureRestClient digitalSignatureRestClient;

  private final ObjectMapper objectMapper = new ObjectMapper();

  private DigitalSignatureRemoteService digitalSignatureRemoteService;

  @BeforeEach
  void setUp() {
    digitalSignatureRemoteService =
        new DigitalSignatureRemoteServiceImpl(digitalSignatureRestClient, objectMapper);
  }

  @Test
  void expectOfficerFormDataVerificationNotPassedWithErrorByDso() {
    var signature = "testSignature";
    LinkedHashMap<String, Object> data = new LinkedHashMap<>();
    data.put("key", "value");
    var serializedData = "{\"key\":\"value\"}";
    var formData = FormDataDto.builder().signature(signature).data(data).build();
    var requestDto = new VerificationRequestDto(signature, serializedData);
    var responseDto =
        new VerificationResponseDto(false, ErrorDto.builder().message("error").build());

    when(digitalSignatureRestClient.verifyOfficer(requestDto)).thenReturn(responseDto);

    assertThrows(
        SignatureValidationException.class,
        () -> digitalSignatureRemoteService.verifyOfficerFormData(formData));

    verify(digitalSignatureRestClient).verifyOfficer(requestDto);
  }

  @Test
  void expectOfficerFormDataVerificationPassedByDso() {
    var signature = "testSignature";
    LinkedHashMap<String, Object> data = new LinkedHashMap<>();
    data.put("key", "value");
    var serializedData = "{\"key\":\"value\"}";
    var formData = FormDataDto.builder().signature(signature).data(data).build();
    var requestDto = new VerificationRequestDto(signature, serializedData);
    var responseDto =
            new VerificationResponseDto(true, null);

    when(digitalSignatureRestClient.verifyOfficer(requestDto)).thenReturn(responseDto);

    digitalSignatureRemoteService.verifyOfficerFormData(formData);

    verify(digitalSignatureRestClient).verifyOfficer(requestDto);
  }

  @Test
  void expectCitizenFormDataVerificationNotPassedWithErrorByDso() {
    var signature = "testSignature";
    LinkedHashMap<String, Object> data = new LinkedHashMap<>();
    data.put("key", "value");
    var serializedData = "{\"key\":\"value\"}";
    var formData = FormDataDto.builder().signature(signature).data(data).build();
    var requestDto = new VerifySubjectRequestDto(List.of(Subject.INDIVIDUAL), signature, serializedData);
    var responseDto =
            new VerifySubjectResponseDto(false, ErrorDto.builder().message("error").build());

    when(digitalSignatureRestClient.verifyCitizen(requestDto)).thenReturn(responseDto);

    assertThrows(
        SignatureValidationException.class,
        () ->
            digitalSignatureRemoteService.verifyCitizenFormData(Collections.emptySet(), formData));

    verify(digitalSignatureRestClient).verifyCitizen(requestDto);
  }

  @Test
  void expectCitizenFormDataVerificationPassedByDso() {
    var allowedSubjects = Set.of(Subject.LEGAL);
    var signature = "testSignature";
    LinkedHashMap<String, Object> data = new LinkedHashMap<>();
    data.put("key", "value");
    var serializedData = "{\"key\":\"value\"}";
    var formData = FormDataDto.builder().signature(signature).data(data).build();
    var requestDto = new VerifySubjectRequestDto(new ArrayList<>(allowedSubjects), signature, serializedData);
    var responseDto =
            new VerifySubjectResponseDto(true, null);

    when(digitalSignatureRestClient.verifyCitizen(requestDto)).thenReturn(responseDto);

    digitalSignatureRemoteService.verifyCitizenFormData(allowedSubjects, formData);

    verify(digitalSignatureRestClient).verifyCitizen(requestDto);
  }
}
