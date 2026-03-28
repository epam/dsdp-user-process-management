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

package com.epam.digital.data.platform.bpmgateway.bphistory.service;

import com.epam.digital.data.platform.bpmgateway.bphistory.exception.JwtValidationException;
import com.epam.digital.data.platform.starter.security.SystemRole;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import org.springframework.stereotype.Component;

@Component
public class JwtInfoProvider {

  private final TokenParser tokenParser;

  public JwtInfoProvider(TokenParser tokenParser) {
    this.tokenParser = tokenParser;
  }

  public JwtClaimsDto getUserClaims(String token) {
    try {
      return tokenParser.parseClaims(token);
    } catch (JwtParsingException e) {
      throw new JwtValidationException("Error while getting JWT claims", e);
    }
  }

  public SystemRole getUserSystemRole(JwtClaimsDto userClaims) {
    return userClaims.getRoles().contains(SystemRole.OFFICER.getName()) ?
        SystemRole.OFFICER : SystemRole.CITIZEN;
  }
}
