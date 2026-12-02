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
import com.epam.digital.data.platform.dso.client.DigitalSignatureClient;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DigitalSignatureRemoteServiceImplTest {
  @Mock
  private DigitalSignatureClient digitalSignatureRestClient;

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  private DigitalSignatureRemoteService digitalSignatureRemoteService;

  @BeforeEach
  void setUp() {
    digitalSignatureRemoteService =
        new DsoDigitalSignatureRemoteServiceImpl(digitalSignatureRestClient, jsonMapper);
  }

  @Test
  void expectOfficerFormDataVerificationNotPassedWithErrorByDso() {
    var signature = "testSignature";
    var accessToken = "token";
    LinkedHashMap<String, Object> data = new LinkedHashMap<>();
    data.put("key", "value");
    var serializedData = "{\"key\":\"value\"}";
    var formData = FormDataDto.builder().signature(signature).data(data).accessToken(accessToken).build();
    var requestDto = new VerificationRequestDto(signature, serializedData);
    var responseDto =
        new VerificationResponseDto(false, ErrorDto.builder().message("error").build());

    when(digitalSignatureRestClient.verifyOfficer(formData.getAccessToken(), requestDto)).thenReturn(responseDto);

    assertThrows(
        SignatureValidationException.class,
        () -> digitalSignatureRemoteService.verifyOfficerFormData(formData));

    verify(digitalSignatureRestClient).verifyOfficer(formData.getAccessToken(), requestDto);
  }

  @Test
  void expectOfficerFormDataVerificationPassedByDso() {
    var signature = "testSignature";
    var accessToken = "token";
    LinkedHashMap<String, Object> data = new LinkedHashMap<>();
    data.put("key", "value");
    var serializedData = "{\"key\":\"value\"}";
    var formData = FormDataDto.builder().signature(signature).data(data).accessToken(accessToken).build();
    var requestDto = new VerificationRequestDto(signature, serializedData);
    var responseDto =
            new VerificationResponseDto(true, null);

    when(digitalSignatureRestClient.verifyOfficer(formData.getAccessToken(), requestDto)).thenReturn(responseDto);

    digitalSignatureRemoteService.verifyOfficerFormData(formData);

    verify(digitalSignatureRestClient).verifyOfficer(formData.getAccessToken(), requestDto);
  }

  @Test
  void expectCitizenFormDataVerificationNotPassedWithErrorByDso() {
    var signature = "testSignature";
    var accessToken = "token";
    LinkedHashMap<String, Object> data = new LinkedHashMap<>();
    data.put("key", "value");
    var serializedData = "{\"key\":\"value\"}";
    var formData = FormDataDto.builder().signature(signature).data(data).accessToken(accessToken).build();
    var requestDto = new VerifySubjectRequestDto(List.of(Subject.INDIVIDUAL), signature, serializedData);
    var responseDto =
            new VerifySubjectResponseDto(false, ErrorDto.builder().message("error").build());

    when(digitalSignatureRestClient.verifyCitizen(formData.getAccessToken(), requestDto)).thenReturn(responseDto);

    assertThrows(
        SignatureValidationException.class,
        () ->
            digitalSignatureRemoteService.verifyCitizenFormData(Collections.emptySet(), formData));

    verify(digitalSignatureRestClient).verifyCitizen(formData.getAccessToken(), requestDto);
  }

  @Test
  void expectCitizenFormDataVerificationPassedByDso() {
    var allowedSubjects = Set.of(Subject.LEGAL);
    var signature = "testSignature";
    var accessToken = "token";
    LinkedHashMap<String, Object> data = new LinkedHashMap<>();
    data.put("key", "value");
    var serializedData = "{\"key\":\"value\"}";
    var formData = FormDataDto.builder().signature(signature).data(data).accessToken(accessToken).build();
    var requestDto = new VerifySubjectRequestDto(new ArrayList<>(allowedSubjects), signature, serializedData);
    var responseDto =
            new VerifySubjectResponseDto(true, null);

    when(digitalSignatureRestClient.verifyCitizen(formData.getAccessToken(), requestDto)).thenReturn(responseDto);

    digitalSignatureRemoteService.verifyCitizenFormData(allowedSubjects, formData);

    verify(digitalSignatureRestClient).verifyCitizen(formData.getAccessToken(), requestDto);
  }

  @Test
  void expectIllegalArgumentExceptionWhenFormDataSerializationFails() {
    var spyMapper = spy(jsonMapper);
    var service = new DsoDigitalSignatureRemoteServiceImpl(digitalSignatureRestClient, spyMapper);
    var formData = FormDataDto.builder().signature("sig").data(new LinkedHashMap<>()).build();
    doThrow(mock(tools.jackson.core.JacksonException.class)).when(spyMapper).writeValueAsString(any());

    assertThrows(IllegalArgumentException.class, () -> service.verifyOfficerFormData(formData));
  }
}
