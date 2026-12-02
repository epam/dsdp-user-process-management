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

import com.epam.digital.data.platform.bpmgateway.bphistory.config.DelegationConfigProperties;
import com.epam.digital.data.platform.bpmgateway.bphistory.config.DelegationConfigProperties.ClaimPaths;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.JwtValidationException;
import com.epam.digital.data.platform.starter.security.SystemRole;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Component
public class JwtInfoProvider {

  private final TokenParser tokenParser;
  private final JwtSecurityContextUtils jwtSecurityContextUtils;
  private final ObjectMapper objectMapper;
  private final ClaimPaths paths;

  public JwtInfoProvider(TokenParser tokenParser, JwtSecurityContextUtils jwtSecurityContextUtils,
      ObjectMapper objectMapper, DelegationConfigProperties properties) {
    this.tokenParser = tokenParser;
    this.jwtSecurityContextUtils = jwtSecurityContextUtils;
    this.objectMapper = objectMapper;
    this.paths = properties.getClaimPaths();
  }

  public JwtClaimsDto getUserClaims(String token) {
    try {
      return tokenParser.parseClaims(token);
    } catch (JwtParsingException e) {
      throw new JwtValidationException("Error while getting JWT claims", e);
    }
  }

  public JwtClaimsDto getCurrentUserClaims() {
    return jwtSecurityContextUtils.getJwtClaimsDto()
        .orElseThrow(() -> new JwtValidationException(
            "Error while getting JWT claims",
            new JwtParsingException("JWT claims not found in security context")));
  }

  public SystemRole getUserSystemRole(JwtClaimsDto userClaims) {
    return userClaims.getRoles().contains(SystemRole.OFFICER.getName()) ?
        SystemRole.OFFICER : SystemRole.CITIZEN;
  }

  public boolean isLegalRepresentative(JwtClaimsDto userClaims) {
    return readBoolean(userClaims, paths.legalRepresentative());
  }

  public boolean getHasStamp(JwtClaimsDto userClaims) {
    return readBoolean(userClaims, paths.hasStamp());
  }

  public String getOrganizationId(JwtClaimsDto userClaims) {
    return readString(userClaims, paths.organizationId());
  }

  private String readString(JwtClaimsDto claims, String pointer) {
    var node = read(claims, pointer);
    return node.isString() ? node.asString() : null;
  }

  private boolean readBoolean(JwtClaimsDto claims, String pointer) {
    var node = read(claims, pointer);
    return node.isBoolean() && node.asBoolean();
  }

  private JsonNode read(JwtClaimsDto claims, String pointer) {
    Map<String, Object> other = claims.getOtherClaims();
    if (other == null) {
      return objectMapper.missingNode();
    }
    return objectMapper.valueToTree(other).at(pointer);
  }
}
