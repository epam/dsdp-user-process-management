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

package com.epam.digital.data.platform.bpmgateway.controller;

import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.exception.LegalRepresentativeAuthorizationException;
import com.epam.digital.data.platform.settings.api.dto.CreateDelegationRequest;
import com.epam.digital.data.platform.settings.api.dto.DelegationDto;
import com.epam.digital.data.platform.settings.api.dto.EmployeeLookupRequest;
import com.epam.digital.data.platform.settings.api.dto.ServiceCatalogItemDto;
import com.epam.digital.data.platform.settings.api.dto.UpdateServiceRequest;
import com.epam.digital.data.platform.settings.client.BpSettingsClient;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class DelegationControllerTest {

  private static final String EMPLOYEE_PIN = "1234567890";
  private static final String DOCUMENT_NUMBER = "AB123456";
  private static final String EMPLOYEE_FULL_NAME = "John Doe";
  private static final String JWT_SUBJECT = "user-id-123";
  private static final String SERVICE_ID = "passport-issue";
  private static final String REMOTE_ERROR = "Remote service error";

  @InjectMocks
  private BpSettingsProxyController controller;

  @Mock
  private JwtInfoProvider jwtInfoProvider;

  @Mock
  private BpSettingsClient bpSettingsClient;

  private JwtClaimsDto jwtClaims;
  private UUID delegationId;

  @BeforeEach
  void setUp() {
    jwtClaims = new JwtClaimsDto();
    jwtClaims.setSubject(JWT_SUBJECT);
    delegationId = UUID.randomUUID();
    doReturn(jwtClaims).when(jwtInfoProvider).getCurrentUserClaims();
  }

  private void authorized() {
    doReturn(true).when(jwtInfoProvider).isLegalRepresentative(jwtClaims);
  }

  private void notAuthorized() {
    doReturn(false).when(jwtInfoProvider).isLegalRepresentative(jwtClaims);
  }

  private EmployeeLookupRequest lookupRequest() {
    return EmployeeLookupRequest.builder()
      .pin(EMPLOYEE_PIN)
      .documentNumber(DOCUMENT_NUMBER)
      .build();
  }

  private CreateDelegationRequest createRequest() {
    return CreateDelegationRequest.builder()
      .pin(EMPLOYEE_PIN)
      .documentNumber(DOCUMENT_NUMBER)
      .build();
  }

  // ── lookupEmployee ────────────────────────────────────────────────────────

  @Test
  void lookupEmployee_shouldReturn200AndPassResponseThrough() {
    var request = lookupRequest();
    var upstreamResponse = DelegationDto.builder()
      .employeeFullName(EMPLOYEE_FULL_NAME)
      .employeePin(EMPLOYEE_PIN)
      .documentNumber(DOCUMENT_NUMBER)
      .build();

    authorized();
    doReturn(upstreamResponse).when(bpSettingsClient).lookupEmployee(request);

    var result = controller.lookupEmployee(request);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isSameAs(upstreamResponse);
    verify(jwtInfoProvider).isLegalRepresentative(jwtClaims);
    verify(bpSettingsClient).lookupEmployee(request);
  }

  @Test
  void lookupEmployee_shouldThrow_whenNotLegalRepresentative() {
    var request = lookupRequest();
    notAuthorized();

    assertThatThrownBy(() -> controller.lookupEmployee(request))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void lookupEmployee_shouldPropagateClientException() {
    var request = lookupRequest();
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR)).when(bpSettingsClient).lookupEmployee(request);

    assertThatThrownBy(() -> controller.lookupEmployee(request))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── getDelegations ────────────────────────────────────────────────────────

  @Test
  void getDelegations_shouldReturn200AndPassPageThrough() {
    Pageable pageable = PageRequest.of(0, 20);
    Page<DelegationDto> page = new PageImpl<>(List.of(new DelegationDto()), pageable, 1);

    authorized();
    doReturn(page).when(bpSettingsClient).getDelegations(pageable);

    var result = controller.getDelegations(pageable);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isSameAs(page);
    assertThat(result.getBody().getTotalElements()).isEqualTo(1);
    verify(bpSettingsClient).getDelegations(pageable);
  }

  @Test
  void getDelegations_shouldReturnEmptyPage_whenNoDelegations() {
    Pageable pageable = PageRequest.of(0, 20);

    authorized();
    doReturn(Page.empty(pageable)).when(bpSettingsClient).getDelegations(pageable);

    var result = controller.getDelegations(pageable);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isNotNull();
    assertThat(result.getBody().getContent()).isEmpty();
    assertThat(result.getBody().getTotalElements()).isZero();
  }

  @Test
  void getDelegations_shouldForwardPageableUnchanged() {
    Pageable pageable = PageRequest.of(3, 7);

    authorized();
    doReturn(Page.empty(pageable)).when(bpSettingsClient).getDelegations(pageable);

    controller.getDelegations(pageable);

    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(bpSettingsClient).getDelegations(captor.capture());
    assertThat(captor.getValue().getPageNumber()).isEqualTo(3);
    assertThat(captor.getValue().getPageSize()).isEqualTo(7);
  }

  @Test
  void getDelegations_shouldThrow_whenNotLegalRepresentative() {
    notAuthorized();

    assertThatThrownBy(() -> controller.getDelegations(PageRequest.of(0, 20)))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void getDelegations_shouldPropagateClientException() {
    Pageable pageable = PageRequest.of(0, 20);

    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR)).when(bpSettingsClient).getDelegations(pageable);

    assertThatThrownBy(() -> controller.getDelegations(pageable))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── getDelegationById ─────────────────────────────────────────────────────

  @Test
  void getDelegationById_shouldReturn200AndPassDtoThrough() {
    var dto = new DelegationDto();

    authorized();
    doReturn(dto).when(bpSettingsClient).getDelegationById(delegationId);

    var result = controller.getDelegationById(delegationId);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isSameAs(dto);
    verify(bpSettingsClient).getDelegationById(delegationId);
  }

  @Test
  void getDelegationById_shouldThrow_whenNotLegalRepresentative() {
    notAuthorized();

    assertThatThrownBy(() -> controller.getDelegationById(delegationId))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void getDelegationById_shouldPropagateClientException() {
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR))
      .when(bpSettingsClient).getDelegationById(delegationId);

    assertThatThrownBy(() -> controller.getDelegationById(delegationId))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── getServiceCatalog ─────────────────────────────────────────────────────

  @Test
  void getServiceCatalog_shouldReturn200WithCatalog() {
    var catalogItem1 = ServiceCatalogItemDto.builder()
      .serviceId("service-1")
      .serviceName("Service 1")
      .enabled(true)
      .build();
    var catalogItem2 = ServiceCatalogItemDto.builder()
      .serviceId("service-2")
      .serviceName("Service 2")
      .enabled(false)
      .build();

    authorized();
    doReturn(List.of(catalogItem1, catalogItem2))
      .when(bpSettingsClient).getServiceCatalog(delegationId);

    var response = controller.getServiceCatalog(delegationId);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).containsExactly(catalogItem1, catalogItem2);
    verify(bpSettingsClient).getServiceCatalog(delegationId);
  }

  @Test
  void getServiceCatalog_shouldReturnEmptyList_whenNoDelegatableServices() {
    authorized();
    doReturn(List.of()).when(bpSettingsClient).getServiceCatalog(delegationId);

    var response = controller.getServiceCatalog(delegationId);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isEmpty();
  }

  @Test
  void getServiceCatalog_shouldThrow_whenNotLegalRepresentative() {
    notAuthorized();

    assertThatThrownBy(() -> controller.getServiceCatalog(delegationId))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void getServiceCatalog_shouldPropagateClientException() {
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR))
      .when(bpSettingsClient).getServiceCatalog(delegationId);

    assertThatThrownBy(() -> controller.getServiceCatalog(delegationId))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── createDelegation ──────────────────────────────────────────────────────

  @Test
  void createDelegation_shouldReturn200_notCreated() {
    var request = createRequest();
    var dto = new DelegationDto();

    authorized();
    doReturn(dto).when(bpSettingsClient).createDelegation(request);

    var result = controller.createDelegation(request);

    // upstream is idempotent and may return an already existing delegation, so 201 would be wrong
    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isSameAs(dto);
    verify(bpSettingsClient).createDelegation(request);
  }

  @Test
  void createDelegation_shouldThrow_whenNotLegalRepresentative() {
    var request = createRequest();
    notAuthorized();

    assertThatThrownBy(() -> controller.createDelegation(request))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void createDelegation_shouldPropagateClientException() {
    var request = createRequest();
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR)).when(bpSettingsClient).createDelegation(request);

    assertThatThrownBy(() -> controller.createDelegation(request))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── grantAllServices ─────────────────────────────────────────────────────

  @Test
  void grantAllServices_shouldReturn200AndPassDtoThrough() {
    var dto = new DelegationDto();

    authorized();
    doReturn(dto).when(bpSettingsClient).grantAllServices(delegationId, 1L);

    var result = controller.grantAllServices(delegationId, 1L);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isSameAs(dto);
    verify(bpSettingsClient).grantAllServices(delegationId, 1L);
  }

  @Test
  void grantAllServices_shouldThrow_whenNotLegalRepresentative() {
    notAuthorized();

    assertThatThrownBy(() -> controller.grantAllServices(delegationId, 1L))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void grantAllServices_shouldPropagateClientException() {
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR))
      .when(bpSettingsClient).grantAllServices(delegationId, 1L);

    assertThatThrownBy(() -> controller.grantAllServices(delegationId, 1L))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── addOrUpdateService ────────────────────────────────────────────────────

  @Test
  void addOrUpdateService_shouldReturn200AndPassDtoThrough() {
    var request = new UpdateServiceRequest();
    var dto = new DelegationDto();

    authorized();
    doReturn(dto).when(bpSettingsClient)
      .addOrUpdateDelegationService(delegationId, SERVICE_ID, request, 1L);

    var result = controller.addOrUpdateService(delegationId, SERVICE_ID, request, 1L);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isSameAs(dto);
    verify(bpSettingsClient).addOrUpdateDelegationService(delegationId, SERVICE_ID, request, 1L);
  }

  @Test
  void addOrUpdateService_shouldPassPathVariablesInCorrectOrder() {
    var request = new UpdateServiceRequest();

    authorized();
    doReturn(new DelegationDto()).when(bpSettingsClient)
      .addOrUpdateDelegationService(delegationId, SERVICE_ID, request, 1L);

    controller.addOrUpdateService(delegationId, SERVICE_ID, request, 1L);

    ArgumentCaptor<UUID> idCaptor = ArgumentCaptor.forClass(UUID.class);
    ArgumentCaptor<String> serviceIdCaptor = ArgumentCaptor.forClass(String.class);
    verify(bpSettingsClient).addOrUpdateDelegationService(
      idCaptor.capture(), serviceIdCaptor.capture(), eq(request), eq(1L));

    assertThat(idCaptor.getValue()).isEqualTo(delegationId);
    assertThat(serviceIdCaptor.getValue()).isEqualTo(SERVICE_ID);
  }

  @Test
  void addOrUpdateService_shouldThrow_whenNotLegalRepresentative() {
    var request = new UpdateServiceRequest();
    notAuthorized();

    assertThatThrownBy(() -> controller.addOrUpdateService(delegationId, SERVICE_ID, request, 1L))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void addOrUpdateService_shouldPropagateClientException() {
    var request = new UpdateServiceRequest();
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR)).when(bpSettingsClient)
      .addOrUpdateDelegationService(delegationId, SERVICE_ID, request, 1L);

    assertThatThrownBy(() -> controller.addOrUpdateService(delegationId, SERVICE_ID, request, 1L))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── deleteServiceFromDelegation ───────────────────────────────────────────

  @Test
  void deleteServiceFromDelegation_shouldReturn200AndPassDtoThrough() {
    var dto = DelegationDto.builder().id(delegationId).build();

    authorized();
    doReturn(dto).when(bpSettingsClient).deleteServiceFromDelegation(delegationId, SERVICE_ID, 1L);

    var result = controller.deleteServiceFromDelegation(delegationId, SERVICE_ID, 1L);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isSameAs(dto);
    verify(bpSettingsClient).deleteServiceFromDelegation(delegationId, SERVICE_ID, 1L);
  }

  @Test
  void deleteServiceFromDelegation_shouldForwardNonUuidServiceIdAsIs() {
    var serviceId = "some.service_id-42";
    var dto = DelegationDto.builder().id(delegationId).build();

    authorized();
    doReturn(dto).when(bpSettingsClient).deleteServiceFromDelegation(delegationId, serviceId, 1L);

    controller.deleteServiceFromDelegation(delegationId, serviceId, 1L);

    verify(bpSettingsClient).deleteServiceFromDelegation(delegationId, serviceId, 1L);
  }

  @Test
  void deleteServiceFromDelegation_shouldThrow_whenNotLegalRepresentative() {
    notAuthorized();

    assertThatThrownBy(() -> controller.deleteServiceFromDelegation(delegationId, SERVICE_ID, 1L))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void deleteServiceFromDelegation_shouldPropagateClientException() {
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR))
      .when(bpSettingsClient).deleteServiceFromDelegation(delegationId, SERVICE_ID, 1L);

    assertThatThrownBy(() -> controller.deleteServiceFromDelegation(delegationId, SERVICE_ID, 1L))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── deleteAllServicesFromDelegation ───────────────────────────────────────

  @Test
  void deleteAllServicesFromDelegation_shouldReturn200AndPassDtoThrough() {
    var dto = DelegationDto.builder().id(delegationId).build();

    authorized();
    doReturn(dto).when(bpSettingsClient).deleteAllServicesFromDelegation(delegationId, 1L);

    var result = controller.deleteAllServicesFromDelegation(delegationId, 1L);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(result.getBody()).isSameAs(dto);
    verify(bpSettingsClient).deleteAllServicesFromDelegation(delegationId, 1L);
  }

  @Test
  void deleteAllServicesFromDelegation_shouldNotRemoveDelegationItself() {
    var dto = DelegationDto.builder().id(delegationId).build();

    authorized();
    doReturn(dto).when(bpSettingsClient).deleteAllServicesFromDelegation(delegationId, 1L);

    controller.deleteAllServicesFromDelegation(delegationId, 1L);

    verify(bpSettingsClient).deleteAllServicesFromDelegation(delegationId, 1L);
    verify(bpSettingsClient, never()).deleteDelegation(delegationId, 1L);
  }

  @Test
  void deleteAllServicesFromDelegation_shouldThrow_whenNotLegalRepresentative() {
    notAuthorized();

    assertThatThrownBy(() -> controller.deleteAllServicesFromDelegation(delegationId, 1L))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void deleteAllServicesFromDelegation_shouldPropagateClientException() {
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR))
      .when(bpSettingsClient).deleteAllServicesFromDelegation(delegationId, 1L);

    assertThatThrownBy(() -> controller.deleteAllServicesFromDelegation(delegationId, 1L))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }

  // ── deleteDelegation ──────────────────────────────────────────────────────

  @Test
  void deleteDelegation_shouldReturn204() {
    authorized();
    doNothing().when(bpSettingsClient).deleteDelegation(delegationId, 1L);

    var result = controller.deleteDelegation(delegationId, 1L);

    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    verify(bpSettingsClient).deleteDelegation(delegationId, 1L);
  }

  @Test
  void deleteDelegation_shouldThrow_whenNotLegalRepresentative() {
    notAuthorized();

    assertThatThrownBy(() -> controller.deleteDelegation(delegationId, 1L))
      .isInstanceOf(LegalRepresentativeAuthorizationException.class);

    verifyNoInteractions(bpSettingsClient);
  }

  @Test
  void deleteDelegation_shouldPropagateClientException() {
    authorized();
    doThrow(new RuntimeException(REMOTE_ERROR))
      .when(bpSettingsClient).deleteDelegation(delegationId, 1L);

    assertThatThrownBy(() -> controller.deleteDelegation(delegationId, 1L))
      .isInstanceOf(RuntimeException.class)
      .hasMessage(REMOTE_ERROR);
  }
}
