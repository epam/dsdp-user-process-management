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

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.HistoryProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.RuntimeProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.exception.LegalRepresentativeAuthorizationException;
import com.epam.digital.data.platform.bpmgateway.util.EmployeeUsernameResolver;
import com.epam.digital.data.platform.settings.client.BpSettingsClient;
import com.epam.digital.data.platform.starter.security.SystemRole;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Encapsulates the business logic that lets a director (legalRepresentative=true)
 * read the process activity of a delegated employee.
 *
 * <p>For each request it validates the director's authorization, resolves the
 * delegated employee's Keycloak username (retrying with the inverted stamp flag
 * when the first lookup yields no processes) and maps the resulting processes to
 * the appropriate response model. The service operates purely on domain types and
 * is intentionally unaware of the transport layer.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DirectorEmployeeActivityService {

  private final JwtInfoProvider jwtInfoProvider;
  private final BpSettingsClient bpSettingsClient;
  private final HistoryProcessService historyProcessService;
  private final HistoryProcessMapper historyProcessMapper;
  private final EmployeeUsernameResolver employeeUsernameResolver;

  /**
   * Returns completed (historical) process instances started by the delegated employee.
   *
   * @param delegationId delegation record identifier
   * @param page         pagination and sorting settings
   * @return mapped list of completed process instances
   */
  public List<HistoryProcessResponse> getEmployeeHistoryInstances(UUID delegationId,
      Pageable page) {
    return getEmployeeInstances(delegationId, page,
        historyProcessService::getCompletedHistoryProcesses,
        historyProcessMapper::toModelList);
  }

  /**
   * Returns active (runtime) process instances started by the delegated employee.
   *
   * @param delegationId delegation record identifier
   * @param page         pagination and sorting settings
   * @return mapped list of active process instances
   */
  public List<RuntimeProcessResponse> getEmployeeRuntimeInstances(UUID delegationId,
      Pageable page) {
    return getEmployeeInstances(delegationId, page,
        historyProcessService::getUncompletedHistoryProcesses,
        historyProcessMapper::toRuntimeModelList);
  }

  private <T> List<T> getEmployeeInstances(UUID delegationId, Pageable page,
      BiFunction<String, Pageable, List<HistoryProcess>> fetch,
      BiFunction<List<HistoryProcess>, SystemRole, List<T>> map) {

    var claims = jwtInfoProvider.getCurrentUserClaims();
    if (!jwtInfoProvider.isLegalRepresentative(claims)) {
      throw new LegalRepresentativeAuthorizationException();
    }

    var delegation = bpSettingsClient.getDelegationById(delegationId);
    var processes = fetchWithStampFallback(fetch, delegation.getEmployeePin(), claims, page);

    return map.apply(processes, jwtInfoProvider.getUserSystemRole(claims));
  }

  private List<HistoryProcess> fetchWithStampFallback(
      BiFunction<String, Pageable, List<HistoryProcess>> fetch, String employeePin,
      JwtClaimsDto claims, Pageable page) {

    var organizationId = jwtInfoProvider.getOrganizationId(claims);
    var hasStamp = jwtInfoProvider.getHasStamp(claims);

    var username = employeeUsernameResolver.compute(employeePin, organizationId, hasStamp);
    var processes = fetch.apply(username, page);
    if (processes.isEmpty()) {
      username = employeeUsernameResolver.compute(employeePin, organizationId, !hasStamp);
      processes = fetch.apply(username, page);
    }
    return processes;
  }
}
