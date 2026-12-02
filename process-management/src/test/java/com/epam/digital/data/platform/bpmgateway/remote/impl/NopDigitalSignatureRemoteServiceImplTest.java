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

import com.epam.digital.data.platform.bpmgateway.remote.DigitalSignatureRemoteService;
import com.epam.digital.data.platform.dso.api.dto.Subject;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class NopDigitalSignatureRemoteServiceImplTest {

  private DigitalSignatureRemoteService nopDigitalSignatureRemoteService;

  @BeforeEach
  void setUp() {
    nopDigitalSignatureRemoteService = new NopDigitalSignatureRemoteServiceImpl();
  }

  @Test
  void verifyOfficerFormData_shouldNotThrowException() {
    var formData = FormDataDto.builder()
        .signature("testSignature")
        .data(new LinkedHashMap<>())
        .build();

    assertDoesNotThrow(() -> nopDigitalSignatureRemoteService.verifyOfficerFormData(formData));
  }

  @Test
  void verifyOfficerFormData_shouldNotThrowExceptionWithComplexFormData() {
    var data = new LinkedHashMap<String, Object>();
    data.put("field1", "value1");
    data.put("field2", 123);
    data.put("field3", true);

    var formData = FormDataDto.builder()
        .signature("complexSignature")
        .data(data)
        .build();

    assertDoesNotThrow(() -> nopDigitalSignatureRemoteService.verifyOfficerFormData(formData));
  }

  @Test
  void verifyOfficerFormData_shouldNotThrowExceptionWithNullSignature() {
    var formData = FormDataDto.builder()
        .signature(null)
        .data(new LinkedHashMap<>())
        .build();

    assertDoesNotThrow(() -> nopDigitalSignatureRemoteService.verifyOfficerFormData(formData));
  }

  @Test
  void verifyCitizenFormData_shouldNotThrowException() {
    var formData = FormDataDto.builder()
        .signature("testSignature")
        .data(new LinkedHashMap<>())
        .build();
    var signatureValidationPack = Collections.<Subject>emptySet();

    assertDoesNotThrow(() ->
        nopDigitalSignatureRemoteService.verifyCitizenFormData(signatureValidationPack, formData));
  }

  @Test
  void verifyCitizenFormData_shouldNotThrowExceptionWithSubjects() {
    var formData = FormDataDto.builder()
        .signature("testSignature")
        .data(new LinkedHashMap<>())
        .build();
    var signatureValidationPack = Set.of(Subject.INDIVIDUAL, Subject.LEGAL);

    assertDoesNotThrow(() ->
        nopDigitalSignatureRemoteService.verifyCitizenFormData(signatureValidationPack, formData));
  }

  @Test
  void verifyCitizenFormData_shouldNotThrowExceptionWithComplexFormDataAndSubjects() {
    var data = new LinkedHashMap<String, Object>();
    data.put("name", "John Doe");
    data.put("age", 30);
    data.put("active", true);

    var formData = FormDataDto.builder()
        .signature("citizenSignature")
        .data(data)
        .build();
    var signatureValidationPack = Set.<Subject>of(Subject.INDIVIDUAL);

    assertDoesNotThrow(() ->
        nopDigitalSignatureRemoteService.verifyCitizenFormData(signatureValidationPack, formData));
  }

  @Test
  void verifyCitizenFormData_shouldNotThrowExceptionWithNullSignature() {
    var formData = FormDataDto.builder()
        .signature(null)
        .data(new LinkedHashMap<>())
        .build();
    var signatureValidationPack = Set.<Subject>of(Subject.LEGAL);

    assertDoesNotThrow(() ->
        nopDigitalSignatureRemoteService.verifyCitizenFormData(signatureValidationPack, formData));
  }
}
