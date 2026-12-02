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
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class NopDigitalSignatureRemoteServiceImpl implements DigitalSignatureRemoteService {

  @Override
  public void verifyOfficerFormData(FormDataDto formData) {
    log.debug("Nop: skipping officer form data signature verification.");
  }

  @Override
  public void verifyCitizenFormData(Set<Subject> signatureValidationPack, FormDataDto formData) {
    log.debug("Nop: skipping citizen form data signature verification.");
  }
}
