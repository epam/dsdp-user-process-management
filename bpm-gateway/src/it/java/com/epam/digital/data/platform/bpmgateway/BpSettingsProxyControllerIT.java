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

package com.epam.digital.data.platform.bpmgateway;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.github.tomakehurst.wiremock.client.WireMock;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;

class BpSettingsProxyControllerIT extends BaseIT {

  private static final String BASE_URL = "/user-process-management/api/delegations";
  private static final String CONTENT_TYPE_JSON = "application/json";
  private static final String SERVICE_ID = "passport-issue";

  // ── stubs ──────────────────────────────────────────────────────────────────

  private void stubGetDelegations(String body) {
    bpSettingsServer.stubFor(
      WireMock.get(urlPathEqualTo("/api/delegations"))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(body)));
  }

  private void stubGetDelegationById(UUID id, String body) {
    bpSettingsServer.stubFor(
      WireMock.get(urlPathEqualTo("/api/delegations/" + id))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(body)));
  }

  private void stubGetDelegationByIdNotFound(UUID id) {
    bpSettingsServer.stubFor(
        WireMock.get(urlPathEqualTo("/api/delegations/" + id))
            .willReturn(aResponse()
                .withStatus(404)
                .withHeader("Content-Type", CONTENT_TYPE_JSON)
                .withBody("{\"traceId\":\"test\",\"code\":\"NOT_FOUND\",\"message\":\"Delegation not found\",\"messageKey\":\"404\"}")));
  }

  private void stubCreateDelegation(String body) {
    bpSettingsServer.stubFor(
      WireMock.post(urlPathEqualTo("/api/delegations"))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(body)));
  }

  private void stubGrantAllServices(UUID id, String body) {
    bpSettingsServer.stubFor(
      WireMock.post(urlPathEqualTo("/api/delegations/" + id + "/services"))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(body)));
  }

  private void stubAddOrUpdateService(UUID delegationId, String serviceId, String body) {
    bpSettingsServer.stubFor(
      WireMock.post(urlPathEqualTo("/api/delegations/" + delegationId + "/services/" + serviceId))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(body)));
  }

  private void stubDeleteServiceFromDelegation(UUID delegationId, String serviceId, String body) {
    bpSettingsServer.stubFor(
      WireMock.delete(urlPathEqualTo("/api/delegations/" + delegationId + "/services/" + serviceId))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(body)));
  }

  private void stubDeleteAllServicesFromDelegation(UUID delegationId, String body) {
    bpSettingsServer.stubFor(
      WireMock.delete(urlPathEqualTo("/api/delegations/" + delegationId + "/services"))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(body)));
  }

  private void stubDeleteDelegation(UUID id) {
    bpSettingsServer.stubFor(
      WireMock.delete(urlPathEqualTo("/api/delegations/" + id))
        .willReturn(aResponse().withStatus(204)));
  }

  private void stubGetServiceCatalog(UUID delegationId, String body) {
    bpSettingsServer.stubFor(
      WireMock.get(urlPathEqualTo("/api/delegations/" + delegationId + "/services"))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(body)));
  }

  private String delegationJson(UUID id) {
    return String.format(
      "{\"id\":\"%s\",\"version\":0,\"employeePin\":\"1A2B3C4\",\"employeeFullName\":\"Test User\"," +
        "\"documentNumber\":\"AB1234567\"," +
        "\"services\":[],\"lastUpdatedByName\":\"admin\",\"updatedAt\":null}", id);
  }

  private String delegationPageJson(UUID id) {
    return "{"
      + "\"content\":[" + delegationJson(id) + "],"
      + "\"number\":0,"
      + "\"size\":20,"
      + "\"totalElements\":1,"
      + "\"totalPages\":1,"
      + "\"first\":true,"
      + "\"last\":true,"
      + "\"empty\":false,"
      + "\"numberOfElements\":1,"
      + "\"pageable\":{\"pageNumber\":0,\"pageSize\":20,\"offset\":0},"
      + "\"sort\":{\"sorted\":false,\"unsorted\":true,\"empty\":true}"
      + "}";
  }

  private String emptyDelegationPageJson() {
    return "{"
      + "\"content\":[],"
      + "\"number\":0,"
      + "\"size\":20,"
      + "\"totalElements\":0,"
      + "\"totalPages\":0,"
      + "\"first\":true,"
      + "\"last\":true,"
      + "\"empty\":true"
      + "}";
  }

  @ParameterizedTest
  @CsvSource({"page,abc", "size,abc", "page,-1", "size,0", "size,-1",
      "page,2147483648", "size,2147483648"})
  void getDelegations_rejectsInvalidPaginationBeforeCallingUpstream(String name, String value)
      throws Exception {
    stubGetDelegations(emptyDelegationPageJson());
    performWithTokenLegalRepresentativeRole(get(BASE_URL).param(name, value))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        .andExpect(jsonPath("$.messageKey").value("400"));
    bpSettingsServer.verify(0, getRequestedFor(urlPathEqualTo("/api/delegations")));
  }

  @ParameterizedTest
  @CsvSource({"notAField", "'notAField,asc'", "'updatedAt,test'", "'employee.pin,asc'"})
  void getDelegations_rejectsInvalidSortBeforeCallingUpstream(String sort) throws Exception {
    stubGetDelegations(emptyDelegationPageJson());
    performWithTokenLegalRepresentativeRole(get(BASE_URL).param("sort", sort))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        .andExpect(jsonPath("$.messageKey").value("400"));
    bpSettingsServer.verify(0, getRequestedFor(urlPathEqualTo("/api/delegations")));
  }

  // ── GET /delegations ───────────────────────────────────────────────────────

  @Test
  void getDelegations_legalRepresentative_returns200WithPage() throws Exception {
    var delegationId = UUID.randomUUID();
    stubGetDelegations(delegationPageJson(delegationId));

    var request = get(BASE_URL).accept(MediaType.APPLICATION_JSON_VALUE);

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains(delegationId.toString());
    assertThat(response).contains("Test User");
    assertThat(response).contains("\"totalElements\":1");
  }

  @Test
  void getDelegations_returns200WithEmptyPage_whenNoDelegations() throws Exception {
    stubGetDelegations(emptyDelegationPageJson());

    var request = get(BASE_URL).accept(MediaType.APPLICATION_JSON_VALUE);

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains("\"totalElements\":0");
  }

  @Test
  void getDelegations_shouldForwardPaginationParamsUpstream() throws Exception {
    stubGetDelegations(emptyDelegationPageJson());

    var request = get(BASE_URL)
      .param("page", "2")
      .param("size", "5")
      .param("sort", "updatedAt,desc")
      .accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isOk());

    bpSettingsServer.verify(getRequestedFor(urlPathEqualTo("/api/delegations"))
      .withQueryParam("page", equalTo("2"))
      .withQueryParam("size", equalTo("5")));
  }

  @Test
  void getDelegations_notLegalRepresentative_returns403() throws Exception {
    var request = get(BASE_URL).accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void getDelegations_citizenRole_returns403() throws Exception {
    var request = get(BASE_URL).accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenCitizenRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void getDelegations_notLegalRepresentative_shouldNotCallUpstream() throws Exception {
    var request = get(BASE_URL).accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenOfficerRole(request).andExpect(status().isForbidden());

    bpSettingsServer.verify(0, getRequestedFor(urlPathEqualTo("/api/delegations")));
  }

  // ── GET /delegations/{delegationId} ───────────────────────────────────────

  @Test
  void getDelegationById_legalRepresentative_returns200() throws Exception {
    var delegationId = UUID.randomUUID();
    stubGetDelegationById(delegationId, delegationJson(delegationId));

    var request = get(BASE_URL + "/" + delegationId)
      .accept(MediaType.APPLICATION_JSON_VALUE);

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains(delegationId.toString());
    assertThat(response).contains("1A2B3C4");
  }

  @Test
  void getDelegationById_upstream404_returns404() throws Exception {
    var delegationId = UUID.randomUUID();
    stubGetDelegationByIdNotFound(delegationId);

    var request = get(BASE_URL + "/" + delegationId)
        .accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenLegalRepresentativeRole(request)
        .andExpect(status().isNotFound());
  }

  @Test
  void getDelegationById_notLegalRepresentative_returns403() throws Exception {
    var request = get(BASE_URL + "/" + UUID.randomUUID())
      .accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void getDelegationById_invalidUuid_returns400() throws Exception {
    var request = get(BASE_URL + "/not-a-uuid")
      .accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isBadRequest());
  }

  // ── GET /delegations/{delegationId}/services ───────────────────────

  @Test
  void getServiceCatalog_legalRepresentative_returns200WithList() throws Exception {
    var delegationId = UUID.randomUUID();
    var catalogJson = "[" +
      "{\"serviceId\":\"service-1\",\"serviceName\":\"Service 1\",\"enabled\":true}," +
      "{\"serviceId\":\"service-2\",\"serviceName\":\"Service 2\",\"enabled\":false}" +
      "]";
    stubGetServiceCatalog(delegationId, catalogJson);

    var request = get(BASE_URL + "/" + delegationId + "/services")
      .accept(MediaType.APPLICATION_JSON_VALUE);

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains("service-1");
    assertThat(response).contains("Service 2");
  }

  @Test
  void getServiceCatalog_notLegalRepresentative_returns403() throws Exception {
    var request = get(BASE_URL + "/" + UUID.randomUUID() + "/services");

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void getServiceCatalog_invalidDelegationUuid_returns400() throws Exception {
    var request = get(BASE_URL + "/not-a-uuid/services");

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isBadRequest());
  }

  // ── POST /delegations ─────────────────────────────────────────────────────

  @Test
  void createDelegation_legalRepresentative_returns200() throws Exception {
    var delegationId = UUID.randomUUID();
    stubCreateDelegation(delegationJson(delegationId));

    var requestBody = "{\"pin\":\"1A2B3C4\",\"documentNumber\":\"AB1234567\"}";
    var request = post(BASE_URL)
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content(requestBody);

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains(delegationId.toString());
  }

  @Test
  void createDelegation_shouldForwardRequestBodyUpstream() throws Exception {
    var delegationId = UUID.randomUUID();
    stubCreateDelegation(delegationJson(delegationId));

    var requestBody = "{\"pin\":\"1A2B3C4\",\"documentNumber\":\"AB1234567\"}";
    var request = post(BASE_URL)
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content(requestBody);

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isOk());

    bpSettingsServer.verify(postRequestedFor(urlPathEqualTo("/api/delegations"))
      .withRequestBody(equalToJson(requestBody, true, true)));
  }

  @Test
  void createDelegation_notLegalRepresentative_returns403() throws Exception {
    var request = post(BASE_URL)
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{\"pin\":\"1A2B3C4\",\"documentNumber\":\"AB1234567\"}");

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  // ── POST /delegations/{delegationId}/services  ─────────────────────────────

  @Test
  void grantAllServices_legalRepresentative_returns200() throws Exception {
    var delegationId = UUID.randomUUID();
    stubGrantAllServices(delegationId, delegationJson(delegationId));

    var request = post(BASE_URL + "/" + delegationId + "/services")
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE);

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains(delegationId.toString());
  }

  @Test
  void grantAllServices_shouldCallUpstreamWithoutRequestBody() throws Exception {
    var delegationId = UUID.randomUUID();
    stubGrantAllServices(delegationId, delegationJson(delegationId));

    var request = post(BASE_URL + "/" + delegationId + "/services")
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isOk());

    bpSettingsServer.verify(
      postRequestedFor(urlPathEqualTo("/api/delegations/" + delegationId + "/services")));
  }

  @Test
  void grantAllServices_notLegalRepresentative_returns403() throws Exception {
    var request = post(BASE_URL + "/" + UUID.randomUUID() + "/services")
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void grantAllServices_invalidDelegationUuid_returns400() throws Exception {
    var request = post(BASE_URL + "/not-a-uuid/services")
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE);

    performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isBadRequest());
  }

  // ── POST /delegations/{delegationId}/services/{serviceId} ─────────────────

  @Test
  void addOrUpdateService_legalRepresentative_returns200() throws Exception {
    var delegationId = UUID.randomUUID();
    stubAddOrUpdateService(delegationId, SERVICE_ID, delegationJson(delegationId));

    var request = post(BASE_URL + "/" + delegationId + "/services/" + SERVICE_ID)
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{\"startDate\":\"2026-01-01T00:00:00.000Z\",\"endDate\":\"2026-12-31T23:59:59.000Z\"}");

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains(delegationId.toString());
  }

  @Test
  void addOrUpdateService_shouldAcceptEmptyBody() throws Exception {
    var delegationId = UUID.randomUUID();
    stubAddOrUpdateService(delegationId, SERVICE_ID, delegationJson(delegationId));

    var request = post(BASE_URL + "/" + delegationId + "/services/" + SERVICE_ID)
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{}");

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isOk());

    bpSettingsServer.verify(postRequestedFor(
      urlPathEqualTo("/api/delegations/" + delegationId + "/services/" + SERVICE_ID)));
  }

  @Test
  void addOrUpdateService_shouldForwardNonUuidServiceIdAsIs() throws Exception {
    var delegationId = UUID.randomUUID();
    var serviceId = "some-service_id-42";
    stubAddOrUpdateService(delegationId, serviceId, delegationJson(delegationId));

    var request = post(BASE_URL + "/" + delegationId + "/services/" + serviceId)
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{}");

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isOk());

    bpSettingsServer.verify(postRequestedFor(
      urlPathEqualTo("/api/delegations/" + delegationId + "/services/" + serviceId)));
  }

  @Test
  void addOrUpdateService_notLegalRepresentative_returns403() throws Exception {
    var request = post(BASE_URL + "/" + UUID.randomUUID() + "/services/" + SERVICE_ID)
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{}");

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void addOrUpdateService_invalidDelegationUuid_returns400() throws Exception {
    var request = post(BASE_URL + "/not-a-uuid/services/" + SERVICE_ID)
      .param("version", "0")
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{}");

    performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isBadRequest());
  }

  // ── DELETE /delegations/{delegationId}/services/{serviceId} ───────────────

  @Test
  void deleteServiceFromDelegation_legalRepresentative_returns200() throws Exception {
    var delegationId = UUID.randomUUID();
    var serviceJson = "{\"id\":\"" + delegationId + "\",\"version\":1,"
      + "\"services\":[{\"serviceId\":\"" + SERVICE_ID + "\",\"serviceName\":\"Passport Issue\","
      + "\"serviceDescription\":\"Issue biometric passport\",\"enabled\":false}]}";
    stubDeleteServiceFromDelegation(delegationId, SERVICE_ID, serviceJson);

    var request = delete(BASE_URL + "/" + delegationId + "/services/" + SERVICE_ID)
      .param("version", "0");

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains(SERVICE_ID);
    assertThat(response).contains("Passport Issue");

    bpSettingsServer.verify(deleteRequestedFor(
      urlPathEqualTo("/api/delegations/" + delegationId + "/services/" + SERVICE_ID)));
  }

  @Test
  void deleteServiceFromDelegation_shouldAcceptNonUuidServiceId() throws Exception {
    var delegationId = UUID.randomUUID();
    var serviceId = "some-service_id-42";
    var serviceJson = "{\"id\":\"" + delegationId + "\","
      + "\"services\":[{\"serviceId\":\"" + serviceId + "\",\"serviceName\":\"Custom Service\"}]}";
    stubDeleteServiceFromDelegation(delegationId, serviceId, serviceJson);

    var request = delete(BASE_URL + "/" + delegationId + "/services/" + serviceId)
      .param("version", "0");

    performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk());
  }

  @Test
  void deleteServiceFromDelegation_notLegalRepresentative_returns403() throws Exception {
    var request = delete(BASE_URL + "/" + UUID.randomUUID() + "/services/" + SERVICE_ID)
      .param("version", "0");

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void deleteServiceFromDelegation_invalidDelegationUuid_returns400() throws Exception {
    var request = delete(BASE_URL + "/not-a-uuid/services/" + SERVICE_ID)
      .param("version", "0");

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isBadRequest());
  }

  // ── DELETE /delegations/{delegationId}/services ───────────────────────────

  @Test
  void deleteAllServicesFromDelegation_legalRepresentative_returns200() throws Exception {
    var delegationId = UUID.randomUUID();
    var servicesJson = "{\"id\":\"" + delegationId + "\",\"version\":2,"
      + "\"services\":["
      + "{\"serviceId\":\"service-1\",\"serviceName\":\"Service 1\",\"enabled\":false},"
      + "{\"serviceId\":\"service-2\",\"serviceName\":\"Service 2\",\"enabled\":false}"
      + "]}";
    stubDeleteAllServicesFromDelegation(delegationId, servicesJson);

    var request = delete(BASE_URL + "/" + delegationId + "/services")
      .param("version", "0");

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains("service-1");
    assertThat(response).contains("service-2");

    bpSettingsServer.verify(deleteRequestedFor(
      urlPathEqualTo("/api/delegations/" + delegationId + "/services")));
  }

  @Test
  void deleteAllServicesFromDelegation_notLegalRepresentative_returns403() throws Exception {
    var request = delete(BASE_URL + "/" + UUID.randomUUID() + "/services")
      .param("version", "0");

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void deleteAllServicesFromDelegation_invalidUuid_returns400() throws Exception {
    var request = delete(BASE_URL + "/not-a-uuid/services")
      .param("version", "0");

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isBadRequest());
  }

  // ── DELETE /delegations/{delegationId} ────────────────────────────────────

  @Test
  void deleteDelegation_legalRepresentative_returns204() throws Exception {
    var delegationId = UUID.randomUUID();
    stubDeleteDelegation(delegationId);

    var request = delete(BASE_URL + "/" + delegationId)
      .param("version", "0");

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isNoContent());

    bpSettingsServer.verify(deleteRequestedFor(urlPathEqualTo("/api/delegations/" + delegationId)));
  }

  @Test
  void deleteDelegation_notLegalRepresentative_returns403() throws Exception {
    var request = delete(BASE_URL + "/" + UUID.randomUUID())
      .param("version", "0");

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void deleteDelegation_invalidUuid_returns400() throws Exception {
    var request = delete(BASE_URL + "/not-a-uuid")
      .param("version", "0");

    performWithTokenLegalRepresentativeRole(request).andExpect(status().isBadRequest());
  }

  // ── POST /delegations/employee-lookup ─────────────────────────────────────

  @Test
  void lookupEmployee_legalRepresentative_returns200() throws Exception {
    var delegationId = UUID.randomUUID();
    bpSettingsServer.stubFor(
      WireMock.post(urlPathEqualTo("/api/delegations/employee-lookup"))
        .willReturn(aResponse()
          .withStatus(200)
          .withHeader("Content-Type", CONTENT_TYPE_JSON)
          .withBody(String.format(
            "{\"id\":\"%s\",\"employeePin\":\"1A2B3C4\",\"employeeFullName\":\"Test User\","
              + "\"documentNumber\":\"AB1234567\",\"services\":[]}", delegationId))));

    var request = post(BASE_URL + "/employee-lookup")
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{\"pin\":\"1A2B3C4\",\"documentNumber\":\"AB1234567\"}");

    var response = performWithTokenLegalRepresentativeRole(request)
      .andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();

    assertThat(response).contains(delegationId.toString());
    assertThat(response).contains("Test User");
  }

  @Test
  void lookupEmployee_notLegalRepresentative_returns403() throws Exception {
    var request = post(BASE_URL + "/employee-lookup")
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{\"pin\":\"1A2B3C4\",\"documentNumber\":\"AB1234567\"}");

    performWithTokenOfficerRole(request)
      .andExpect(status().isForbidden());
  }

  @Test
  void lookupEmployee_notLegalRepresentative_shouldNotCallUpstream() throws Exception {
    var request = post(BASE_URL + "/employee-lookup")
      .accept(MediaType.APPLICATION_JSON_VALUE)
      .contentType(MediaType.APPLICATION_JSON_VALUE)
      .content("{\"pin\":\"1A2B3C4\",\"documentNumber\":\"AB1234567\"}");

    performWithTokenOfficerRole(request).andExpect(status().isForbidden());

    bpSettingsServer.verify(0,
      postRequestedFor(urlPathEqualTo("/api/delegations/employee-lookup")));
  }
}
