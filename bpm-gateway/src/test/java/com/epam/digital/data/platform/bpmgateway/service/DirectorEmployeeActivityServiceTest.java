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

package com.epam.digital.data.platform.bpmgateway.service;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.HistoryProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.RuntimeProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.exception.LegalRepresentativeAuthorizationException;
import com.epam.digital.data.platform.bpmgateway.util.EmployeeUsernameResolver;
import com.epam.digital.data.platform.settings.api.dto.DelegationDto;
import com.epam.digital.data.platform.settings.client.BpSettingsClient;
import com.epam.digital.data.platform.starter.security.SystemRole;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class DirectorEmployeeActivityServiceTest {

  private static final UUID DELEGATION_ID = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
  private static final String EMPLOYEE_PIN = "1234567";
  private static final String DIRECTOR_ORGANIZATION_ID = "1000000001";
  private static final String PRIMARY_USERNAME = "primary-username";
  private static final String FALLBACK_USERNAME = "fallback-username";

  @Mock
  private JwtInfoProvider jwtInfoProvider;
  @Mock
  private BpSettingsClient bpSettingsClient;
  @Mock
  private HistoryProcessService historyProcessService;
  @Mock
  private HistoryProcessMapper historyProcessMapper;
  @Mock
  private EmployeeUsernameResolver employeeUsernameResolver;
  @InjectMocks
  private DirectorEmployeeActivityService service;

  private JwtClaimsDto claims;
  private Pageable page;

  @BeforeEach
  void setUp() {
    claims = new JwtClaimsDto();
    page = PageRequest.of(0, 10);
  }

  @Test
  @DisplayName("getEmployeeHistoryInstances resolves the employee and maps completed processes")
  void getEmployeeHistoryInstances_shouldReturnMappedProcesses() {
    var processes = List.of(new HistoryProcess());
    var expected = List.of(new HistoryProcessResponse());
    stubAuthorizedDirector(false);
    when(employeeUsernameResolver.compute(EMPLOYEE_PIN, DIRECTOR_ORGANIZATION_ID, false))
        .thenReturn(PRIMARY_USERNAME);
    when(historyProcessService.getCompletedHistoryProcesses(PRIMARY_USERNAME, page))
        .thenReturn(processes);
    when(jwtInfoProvider.getUserSystemRole(claims)).thenReturn(SystemRole.OFFICER);
    when(historyProcessMapper.toModelList(processes, SystemRole.OFFICER)).thenReturn(expected);

    var result = service.getEmployeeHistoryInstances(DELEGATION_ID, page);

    assertSame(expected, result);
  }

  @Test
  @DisplayName("getEmployeeRuntimeInstances resolves the employee and maps active processes")
  void getEmployeeRuntimeInstances_shouldReturnMappedProcesses() {
    var processes = List.of(new HistoryProcess());
    var expected = List.of(new RuntimeProcessResponse());
    stubAuthorizedDirector(false);
    when(employeeUsernameResolver.compute(EMPLOYEE_PIN, DIRECTOR_ORGANIZATION_ID, false))
        .thenReturn(PRIMARY_USERNAME);
    when(historyProcessService.getUncompletedHistoryProcesses(PRIMARY_USERNAME, page))
        .thenReturn(processes);
    when(jwtInfoProvider.getUserSystemRole(claims)).thenReturn(SystemRole.CITIZEN);
    when(historyProcessMapper.toRuntimeModelList(processes, SystemRole.CITIZEN))
        .thenReturn(expected);

    var result = service.getEmployeeRuntimeInstances(DELEGATION_ID, page);

    assertSame(expected, result);
  }

  @Test
  @DisplayName("throws LegalRepresentativeAuthorizationException when the caller is not a director")
  void getEmployeeHistoryInstances_shouldThrow_whenNotLegalRepresentative() {
    when(jwtInfoProvider.getCurrentUserClaims()).thenReturn(claims);
    when(jwtInfoProvider.isLegalRepresentative(claims)).thenReturn(false);

    assertThrows(LegalRepresentativeAuthorizationException.class,
        () -> service.getEmployeeHistoryInstances(DELEGATION_ID, page));

    verifyNoInteractions(bpSettingsClient, historyProcessService, historyProcessMapper,
        employeeUsernameResolver);
  }

  @Test
  @DisplayName("retries with the inverted stamp flag when the first lookup yields no processes")
  void getEmployeeHistoryInstances_shouldRetryWithInvertedStamp_whenFirstLookupEmpty() {
    var processes = List.of(new HistoryProcess());
    var expected = List.of(new HistoryProcessResponse());
    stubAuthorizedDirector(false);
    when(employeeUsernameResolver.compute(EMPLOYEE_PIN, DIRECTOR_ORGANIZATION_ID, false))
        .thenReturn(PRIMARY_USERNAME);
    when(employeeUsernameResolver.compute(EMPLOYEE_PIN, DIRECTOR_ORGANIZATION_ID, true))
        .thenReturn(FALLBACK_USERNAME);
    when(historyProcessService.getCompletedHistoryProcesses(PRIMARY_USERNAME, page))
        .thenReturn(List.of());
    when(historyProcessService.getCompletedHistoryProcesses(FALLBACK_USERNAME, page))
        .thenReturn(processes);
    when(jwtInfoProvider.getUserSystemRole(claims)).thenReturn(SystemRole.OFFICER);
    when(historyProcessMapper.toModelList(processes, SystemRole.OFFICER)).thenReturn(expected);

    var result = service.getEmployeeHistoryInstances(DELEGATION_ID, page);

    assertSame(expected, result);
    verify(employeeUsernameResolver).compute(EMPLOYEE_PIN, DIRECTOR_ORGANIZATION_ID, true);
    verify(historyProcessService).getCompletedHistoryProcesses(FALLBACK_USERNAME, page);
    verify(historyProcessService, never()).getUncompletedHistoryProcesses(FALLBACK_USERNAME, page);
  }

  private void stubAuthorizedDirector(boolean hasStamp) {
    when(jwtInfoProvider.getCurrentUserClaims()).thenReturn(claims);
    when(jwtInfoProvider.isLegalRepresentative(claims)).thenReturn(true);
    when(bpSettingsClient.getDelegationById(DELEGATION_ID))
        .thenReturn(DelegationDto.builder().id(DELEGATION_ID).employeePin(EMPLOYEE_PIN).build());
    when(jwtInfoProvider.getOrganizationId(claims)).thenReturn(DIRECTOR_ORGANIZATION_ID);
    when(jwtInfoProvider.getHasStamp(claims)).thenReturn(hasStamp);
  }
}
