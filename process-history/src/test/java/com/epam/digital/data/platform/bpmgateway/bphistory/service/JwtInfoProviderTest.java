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

package com.epam.digital.data.platform.bpmgateway.bphistory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.bpmgateway.bphistory.config.DelegationConfigProperties;
import com.epam.digital.data.platform.bpmgateway.bphistory.config.DelegationConfigProperties.ClaimPaths;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.JwtValidationException;
import com.epam.digital.data.platform.starter.security.SystemRole;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import jakarta.validation.Validation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class JwtInfoProviderTest {

  private static final String MOCK_CLAIM = "mock";

  private static final ClaimPaths CLAIM_PATHS = new ClaimPaths(
      "/mock/organizationId",
      "/mock/legalRepresentative",
      "/mock/hasStamp");

  @Mock
  private TokenParser tokenParser;

  @Mock
  private JwtSecurityContextUtils jwtSecurityContextUtils;

  private JwtInfoProvider jwtInfoProvider;

  private JwtInfoProvider providerWith(ClaimPaths paths) {
    var properties = new DelegationConfigProperties();
    properties.setClaimPaths(paths);
    return new JwtInfoProvider(tokenParser, jwtSecurityContextUtils, JsonMapper.builder().build(),
        properties);
  }

  @BeforeEach
  void setUp() {
    jwtInfoProvider = providerWith(CLAIM_PATHS);
  }

  @Test
  @DisplayName("Should return parsed jwt claims when access token is valid")
  void shouldReturnUserClaimsWhenTokenIsValid() {
    var token = "access-token";
    var expectedClaims = new JwtClaimsDto();

    when(tokenParser.parseClaims(token)).thenReturn(expectedClaims);

    var actualClaims = jwtInfoProvider.getUserClaims(token);

    assertThat(actualClaims).isSameAs(expectedClaims);
  }

  @Test
  @DisplayName("Should wrap parsing exception when access token is invalid")
  void shouldThrowJwtValidationExceptionWhenTokenParsingFails() {
    var token = "invalid-token";

    when(tokenParser.parseClaims(token)).thenThrow(new JwtParsingException("Invalid jwt"));

    assertThatThrownBy(() -> jwtInfoProvider.getUserClaims(token))
      .isInstanceOf(JwtValidationException.class)
      .hasMessage("Error while getting JWT claims")
      .hasCauseInstanceOf(JwtParsingException.class);
  }

  @Test
  @DisplayName("Should return current user claims from spring security context")
  void shouldReturnCurrentUserClaimsFromSecurityContext() {
    var expectedClaims = new JwtClaimsDto();

    when(jwtSecurityContextUtils.getJwtClaimsDto()).thenReturn(Optional.of(expectedClaims));

    var actualClaims = jwtInfoProvider.getCurrentUserClaims();

    assertThat(actualClaims).isSameAs(expectedClaims);
  }

  @Test
  @DisplayName("Should throw validation exception when jwt claims are absent in spring security context")
  void shouldThrowJwtValidationExceptionWhenCurrentUserClaimsAreAbsent() {
    when(jwtSecurityContextUtils.getJwtClaimsDto()).thenReturn(Optional.empty());

    assertThatThrownBy(() -> jwtInfoProvider.getCurrentUserClaims())
      .isInstanceOf(JwtValidationException.class)
      .hasMessage("Error while getting JWT claims")
      .hasCauseInstanceOf(JwtParsingException.class)
      .extracting(Throwable::getCause)
      .extracting(Throwable::getMessage)
      .isEqualTo("JWT claims not found in security context");
  }

  @Test
  @DisplayName("Should return officer role when user contains officer system role")
  void shouldReturnOfficerRoleWhenOfficerRolePresent() {
    var claims = new JwtClaimsDto();
    claims.setRoles(List.of(SystemRole.OFFICER.getName()));

    var role = jwtInfoProvider.getUserSystemRole(claims);

    assertThat(role).isEqualTo(SystemRole.OFFICER);
  }

  @Test
  @DisplayName("Should return citizen role when officer role is absent")
  void shouldReturnCitizenRoleWhenOfficerRoleAbsent() {
    var claims = new JwtClaimsDto();
    claims.setRoles(List.of(SystemRole.CITIZEN.getName()));

    var role = jwtInfoProvider.getUserSystemRole(claims);

    assertThat(role).isEqualTo(SystemRole.CITIZEN);
  }

  // ── isLegalRepresentative tests ───────────────────────────────────────────

  @Test
  @DisplayName("Should return true when legal claim is true")
  void shouldReturnTrueWhenLegalIsTrue() {
    var claims = buildClaimsWith("legalRepresentative", true);

    assertThat(jwtInfoProvider.isLegalRepresentative(claims)).isTrue();
  }

  @Test
  @DisplayName("Should return false when legal claim is false")
  void shouldReturnFalseWhenLegalIsFalse() {
    var claims = buildClaimsWith("legalRepresentative", false);

    assertThat(jwtInfoProvider.isLegalRepresentative(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when legal claim is null")
  void shouldReturnFalseWhenLegalIsNull() {
    var claims = buildClaimsWith("legalRepresentative", null);

    assertThat(jwtInfoProvider.isLegalRepresentative(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when legal claim is not a boolean")
  void shouldReturnFalseWhenLegalIsNotBoolean() {
    var claims = buildClaimsWith("legalRepresentative", "true");

    assertThat(jwtInfoProvider.isLegalRepresentative(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when otherClaims is null")
  void shouldReturnFalseWhenOtherClaimsIsNull() {
    var claims = mock(JwtClaimsDto.class);
    when(claims.getOtherClaims()).thenReturn(null);

    assertThat(jwtInfoProvider.isLegalRepresentative(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when otherClaims is empty")
  void shouldReturnFalseWhenOtherClaimsIsEmpty() {
    assertThat(jwtInfoProvider.isLegalRepresentative(new JwtClaimsDto())).isFalse();
  }

  @Test
  @DisplayName("Should return false when legal claim is absent from its parent claim")
  void shouldReturnFalseWhenLegalIsAbsent() {
    var claims = new JwtClaimsDto();
    claims.getOtherClaims().put(MOCK_CLAIM, new HashMap<String, Object>());

    assertThat(jwtInfoProvider.isLegalRepresentative(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when parent claim has unexpected type")
  void shouldReturnFalseWhenParentClaimIsNotAnObject() {
    var claims = new JwtClaimsDto();
    claims.getOtherClaims().put(MOCK_CLAIM, "not-a-map");

    assertThat(jwtInfoProvider.isLegalRepresentative(claims)).isFalse();
  }

  // ── getOrganizationId tests ──────────────────────────────────────────────────────────

  @Test
  @DisplayName("Should return organization ID string when claim is present")
  void getOrganizationId_shouldReturnOrganizationId_whenClaimPresent() {
    var claims = buildClaimsWith("organizationId", "1000000001");

    assertThat(jwtInfoProvider.getOrganizationId(claims)).isEqualTo("1000000001");
  }

  @Test
  @DisplayName("Should return null when organizationId is absent from its parent claim")
  void getOrganizationId_shouldReturnNull_whenOrganizationIdAbsent() {
    var claims = new JwtClaimsDto();
    claims.getOtherClaims().put(MOCK_CLAIM, new HashMap<String, Object>());

    assertThat(jwtInfoProvider.getOrganizationId(claims)).isNull();
  }

  @Test
  @DisplayName("Should return null when otherClaims is empty")
  void getOrganizationId_shouldReturnNull_whenOtherClaimsEmpty() {
    assertThat(jwtInfoProvider.getOrganizationId(new JwtClaimsDto())).isNull();
  }

  @Test
  @DisplayName("Should return null when otherClaims is null")
  void getOrganizationId_shouldReturnNull_whenOtherClaimsNull() {
    var claims = mock(JwtClaimsDto.class);
    when(claims.getOtherClaims()).thenReturn(null);

    assertThat(jwtInfoProvider.getOrganizationId(claims)).isNull();
  }

  @Test
  @DisplayName("Should return null when organizationId is not a String")
  void getOrganizationId_shouldReturnNull_whenOrganizationIdIsNotString() {
    var claims = buildClaimsWith("organizationId", 12345);

    assertThat(jwtInfoProvider.getOrganizationId(claims)).isNull();
  }

  @Test
  @DisplayName("Should return null when parent claim has unexpected type")
  void getOrganizationId_shouldReturnNull_whenParentClaimIsNotAnObject() {
    var claims = new JwtClaimsDto();
    claims.getOtherClaims().put(MOCK_CLAIM, "not-a-map");

    assertThat(jwtInfoProvider.getOrganizationId(claims)).isNull();
  }

  // ── getHasStamp tests ─────────────────────────────────────────────────────

  @Test
  @DisplayName("Should return true when hasStamp claim is true")
  void getHasStamp_shouldReturnTrue_whenClaimIsTrue() {
    var claims = buildClaimsWith("hasStamp", true);

    assertThat(jwtInfoProvider.getHasStamp(claims)).isTrue();
  }

  @Test
  @DisplayName("Should return false when hasStamp claim is false")
  void getHasStamp_shouldReturnFalse_whenClaimIsFalse() {
    var claims = buildClaimsWith("hasStamp", false);

    assertThat(jwtInfoProvider.getHasStamp(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when hasStamp claim is absent from its parent claim")
  void getHasStamp_shouldReturnFalse_whenClaimAbsent() {
    var claims = new JwtClaimsDto();
    claims.getOtherClaims().put(MOCK_CLAIM, new HashMap<String, Object>());

    assertThat(jwtInfoProvider.getHasStamp(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when hasStamp claim is null")
  void getHasStamp_shouldReturnFalse_whenClaimIsNull() {
    var claims = buildClaimsWith("hasStamp", null);

    assertThat(jwtInfoProvider.getHasStamp(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when otherClaims is empty")
  void getHasStamp_shouldReturnFalse_whenOtherClaimsEmpty() {
    assertThat(jwtInfoProvider.getHasStamp(new JwtClaimsDto())).isFalse();
  }

  @Test
  @DisplayName("Should return false when otherClaims is null")
  void getHasStamp_shouldReturnFalse_whenOtherClaimsNull() {
    var claims = mock(JwtClaimsDto.class);
    when(claims.getOtherClaims()).thenReturn(null);

    assertThat(jwtInfoProvider.getHasStamp(claims)).isFalse();
  }

  @Test
  @DisplayName("Should return false when parent claim has unexpected type")
  void getHasStamp_shouldReturnFalse_whenParentClaimIsNotAnObject() {
    var claims = new JwtClaimsDto();
    claims.getOtherClaims().put(MOCK_CLAIM, "not-a-map");

    assertThat(jwtInfoProvider.getHasStamp(claims)).isFalse();
  }

  // ── configured claim paths ────────────────────────────────────────────────

  @Test
  @DisplayName("Should resolve claims through the configured paths")
  void extraction_shouldFollowConfiguredPaths() {
    var provider = providerWith(new ClaimPaths("/org/id", "/legal", "/stamp"));
    var claims = new JwtClaimsDto();
    claims.getOtherClaims().put("org", Map.of("id", "X1"));
    claims.getOtherClaims().put("legal", true);
    claims.getOtherClaims().put("stamp", true);

    assertThat(provider.getOrganizationId(claims)).isEqualTo("X1");
    assertThat(provider.isLegalRepresentative(claims)).isTrue();
    assertThat(provider.getHasStamp(claims)).isTrue();
  }

  @Test
  @DisplayName("Should fail validation when a claim path is blank")
  void claimPaths_shouldFailValidation_whenAPointerIsBlank() {
    var properties = new DelegationConfigProperties();
    properties.setClaimPaths(new ClaimPaths("/o", "/l", " "));

    try (var factory = Validation.buildDefaultValidatorFactory()) {
      assertThat(factory.getValidator().validate(properties))
          .extracting(violation -> violation.getPropertyPath().toString())
          .containsExactly("claimPaths.hasStamp");
    }
  }

  @Test
  @DisplayName("Should fail validation when claim paths are missing")
  void claimPaths_shouldFailValidation_whenMissing() {
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      assertThat(factory.getValidator().validate(new DelegationConfigProperties()))
          .extracting(violation -> violation.getPropertyPath().toString())
          .containsExactly("claimPaths");
    }
  }

  private JwtClaimsDto buildClaimsWith(String key, Object value) {
    var mockClaim = new HashMap<String, Object>();
    mockClaim.put(key, value);

    var claims = new JwtClaimsDto();
    claims.getOtherClaims().put(MOCK_CLAIM, mockClaim);
    return claims;
  }
}
