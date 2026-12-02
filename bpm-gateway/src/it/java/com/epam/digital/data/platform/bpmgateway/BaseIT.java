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

package com.epam.digital.data.platform.bpmgateway;

import com.epam.digital.data.platform.bpmgateway.bphistory.repository.HistoryProcessRepository;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.HistoryTaskRepository;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.BpmHistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.BpmHistoryTask;
import com.epam.digital.data.platform.bpmgateway.audit.service.TraceService;
import com.epam.digital.data.platform.bpmgateway.config.TokenConfig;
import com.epam.digital.data.platform.bpmgateway.model.StubRequest;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.matching.ContentPattern;
import com.github.tomakehurst.wiremock.matching.UrlPattern;
import io.zonky.test.db.AutoConfigureEmbeddedDatabase;
import lombok.SneakyThrows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.serializer.support.SerializingConverter;
import org.springframework.http.HttpMethod;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;
import java.util.function.Function;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    classes = {BpmGatewayApplication.class})
@AutoConfigureEmbeddedDatabase(provider = AutoConfigureEmbeddedDatabase.DatabaseProvider.EMBEDDED)
public abstract class BaseIT {

  private static final String REQUEST_ID = "1";

  @Autowired
  protected TokenConfig tokenConfig;
  @Autowired
  @Qualifier("form-provider")
  protected WireMockServer formProviderServer;
  @Autowired
  @Qualifier("digital-signature")
  protected WireMockServer digitalSignatureService;
  @Autowired
  @Qualifier("bpms")
  protected WireMockServer bpmServer;
  @Autowired
  @Qualifier("ceph")
  protected WireMockServer cephServer;
  @Autowired
  @Qualifier("externalContextMockServer")
  protected WireMockServer externalContextMockServer;
  @Autowired
  @Qualifier("bp-settings")
  protected WireMockServer bpSettingsServer;
  @Autowired
  protected MockMvc mockMvc;
  @Autowired
  protected JsonMapper jsonMapper;
  @Value("${storage.backend.ceph.bucket}")
  private String cephBucketName;
  @Autowired
  protected HistoryProcessRepository processRepository;
  @Autowired
  protected HistoryTaskRepository taskRepository;

  @MockitoBean
  protected TraceService traceService;

  // Audit delivery is external to these HTTP/database tests. A real producer waits for
  // localhost Kafka metadata and prevents the async executor from stopping on shutdown.
  @MockitoBean(name = "auditReplyTemplate", enforceOverride = true)
  protected KafkaTemplate<?, ?> auditReplyTemplate;

  private final SerializingConverter serializingConverter = new SerializingConverter();

  @BeforeAll
  public static void setUpClass() {
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
  }

  @BeforeEach
  public void setUp() {
    when(traceService.getRequestId()).thenReturn(REQUEST_ID);
    MDC.put("traceId", "someId");
  }

  @AfterEach
  public void tearDown() {
    bpmServer.resetAll();
    cephServer.resetAll();
    externalContextMockServer.resetAll();
    bpSettingsServer.resetAll();
    processRepository.deleteAll();
    taskRepository.deleteAll();
  }

  protected BpmHistoryProcess createBpmHistoryProcessAndSaveToDatabase(String id,
      String processDefinitionId, LocalDateTime startTime, String state, String startUserId,
      String businessKey) {
    var processInstance = new BpmHistoryProcess();
    processInstance.setProcessInstanceId(id);
    processInstance.setProcessDefinitionId(processDefinitionId);
    processInstance.setStartTime(startTime);
    processInstance.setState(state);
    processInstance.setStartUserId(startUserId);
    processInstance.setBusinessKey(businessKey);
    return processRepository.save(processInstance);
  }

  protected BpmHistoryTask createBpmHistoryTaskAndSaveToDatabase(String id,
      String rootProcessInstanceId, LocalDateTime startTime, LocalDateTime endTime,
      String assignee) {
    var task = new BpmHistoryTask();
    task.setActivityInstanceId(id);
    task.setRootProcessInstanceId(rootProcessInstanceId);
    task.setStartTime(startTime);
    task.setEndTime(endTime);
    task.setAssignee(assignee);
    return taskRepository.save(task);
  }

  private void mockRequest(WireMockServer mockServer, StubRequest stubRequest) {
    var mappingBuilderMethod = getMappingBuilderMethod(stubRequest.getMethod());
    var mappingBuilder = mappingBuilderMethod.apply(stubRequest.getPath());
    stubRequest.getQueryParams().forEach(mappingBuilder::withQueryParam);
    stubRequest.getRequestHeaders().forEach(
        (header, values) -> values.forEach(value -> mappingBuilder.withHeader(header, value)));
    if (Objects.nonNull(stubRequest.getRequestBody())) {
      mappingBuilder.withRequestBody(stubRequest.getRequestBody());
    }

    var response = aResponse().withStatus(stubRequest.getStatus());
    stubRequest.getResponseHeaders()
        .forEach((header, values) -> response.withHeader(header, values.toArray(new String[0])));
    if (Objects.nonNull(stubRequest.getResponseBody())) {
      response.withBody(stubRequest.getResponseBody());
    }

    mockServer.stubFor(mappingBuilder.willReturn(response));
  }

  private Function<UrlPattern, MappingBuilder> getMappingBuilderMethod(HttpMethod method) {
    return switch (method.name()) {
      case "GET" -> WireMock::get;
      case "PUT" -> WireMock::put;
      case "POST" -> WireMock::post;
      case "DELETE" -> WireMock::delete;
      case "HEAD" -> WireMock::head;
      case "OPTIONS" -> WireMock::options;
      case "PATCH" -> WireMock::patch;
      case "TRACE" -> WireMock::trace;
      default ->
          throw new IllegalStateException("All http methods are mapped with mapping builder");
    };
  }

  protected void mockBpmsRequest(StubRequest stubRequest) {
    mockRequest(bpmServer, stubRequest);
  }

  protected <T> T performForObjectAsCitizen(MockHttpServletRequestBuilder request,
      Class<T> tClass) {
    return performForObjectAsCitizenAndExpect(request, tClass, status().isOk());
  }

  protected <T> T performForObjectAsCitizenAndExpect(MockHttpServletRequestBuilder request,
      Class<T> tClass, ResultMatcher status) {
    return performForObject(performWithTokenCitizenRole(request), tClass, status);
  }

  protected <T> T performForObjectAsOfficer(MockHttpServletRequestBuilder request,
      Class<T> tClass) {
    return performForObjectAsOfficerAndExpect(request, tClass, status().isOk());
  }

  protected <T> T performForObjectAsOfficerAndExpect(MockHttpServletRequestBuilder request,
      Class<T> tClass, ResultMatcher status) {
    return performForObject(performWithTokenOfficerRole(request), tClass, status);
  }

  @SneakyThrows
  protected <T> T performForObject(ResultActions resultActions, Class<T> tClass,
      ResultMatcher status) {
    var json = resultActions
        .andExpect(status)
        .andReturn()
        .getResponse()
        .getContentAsString(StandardCharsets.UTF_8);
    return jsonMapper.readValue(json, tClass);
  }

  @SneakyThrows
  protected ResultActions performWithTokenOfficerRole(MockHttpServletRequestBuilder request) {
    return mockMvc
        .perform(request.header(tokenConfig.getName(), tokenConfig.getValueWithRoleOfficer()));
  }

  @SneakyThrows
  protected ResultActions performWithTokenCitizenRole(MockHttpServletRequestBuilder request) {
    return mockMvc
        .perform(request.header(tokenConfig.getName(), tokenConfig.getValueWithRoleCitizen()));
  }

  @SneakyThrows
  protected ResultActions performWithTokenLegalRepresentativeRole(
      MockHttpServletRequestBuilder request) {
    return mockMvc.perform(
        request.header(tokenConfig.getName(),
            tokenConfig.getValueWithRoleLegalRepresentative()));
  }

  protected void mockPutStartFormCephKey(String body) {
    mockRequest(cephServer, StubRequest.builder()
        .method(HttpMethod.GET)
        .path(urlPathEqualTo("/"))
        .status(200)
        .responseBody("<?xml version=\"1.0\" encoding=\"UTF-8\"?><ListAllMyBucketsResult>"
            + "<Buckets><Bucket><Name>" + cephBucketName + "</Name></Bucket></Buckets>"
            + "</ListAllMyBucketsResult>")
        .build());
    mockRequest(cephServer, StubRequest.builder()
        .method(HttpMethod.PUT)
        .path(urlMatching(
            String.format("/%s/process-definition/testKey/start-form/.*", cephBucketName)))
        .requestBody(containing(body))
        .status(200)
        .build());
  }

  @SneakyThrows
  public void mockValidationFormData(int status, String respBody) {
    mockRequest(formProviderServer, StubRequest.builder()
        .method(HttpMethod.POST)
        .path(urlPathEqualTo("/api/form-submissions/formKey/validate"))
        .requestBody(equalTo(
            "{\"data\":{\"formData\":\"testData\"},\"processInstanceId\":\"processInstanceId\"}"))
        .status(status)
        .responseBody(respBody)
        .responseHeaders(Map.of("Content-Type", List.of("application/json")))
        .build());
  }

  protected void mockGetForm() {
    mockGetForm("{\"components\":[]}");
  }

  @SneakyThrows
  public void mockGetForm(String respBody) {
    mockRequest(formProviderServer, StubRequest.builder()
        .method(HttpMethod.GET)
        .path(urlPathEqualTo("/formKey"))
        .status(200)
        .responseBody(respBody)
        .responseHeaders(Map.of("Content-Type", List.of("application/json")))
        .build());
  }

  protected void mockExternalContextGetStep(String key, Object value) {
    externalContextMockServer.stubFor(
        get(urlPathMatching(String.format("/v1alpha/applications/[^/]+/steps/%s", key)))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(serializeForExternalContext(value)))
    );
  }

  protected void mockExternalContextPutStep() {
    externalContextMockServer.stubFor(
        put(urlPathMatching("/v1alpha/applications/[^/]+/steps/[^/]+"))
            .willReturn(ok())
    );
  }

  @SneakyThrows
  private String serializeForExternalContext(Object value) {
    if (value == null) {
      return "\"\"";
    }
    byte[] bytes = serializingConverter.convert(value);
    String base64 = Base64.getEncoder().encodeToString(bytes);
    return jsonMapper.writeValueAsString(base64);
  }

  @SneakyThrows
  protected final String fileContent(String filePath) {
    var resource = BaseIT.class.getResource(filePath);
    if (Objects.isNull(resource)) {
      throw new IllegalArgumentException(
          String.format("Resource %s not found in classpath", filePath));
    }
    return Files.readString(Paths.get(resource.toURI()), StandardCharsets.UTF_8);
  }

  protected <T> T performForObjectAsOfficerWithStatus(MockHttpServletRequestBuilder request,
      Class<T> tClass, ResultMatcher resultMatcher) {
    return performForObjectWithStatus(performWithTokenOfficerRole(request), tClass,
        resultMatcher);
  }

  @SneakyThrows
  protected <T> T performForObjectWithStatus(ResultActions actions, Class<T> tClass,
      ResultMatcher resultMatcher) {
    var json = actions
        .andExpect(resultMatcher)
        .andReturn()
        .getResponse()
        .getContentAsString(StandardCharsets.UTF_8);
    return jsonMapper.readValue(json, tClass);
  }

  protected ResultActions performWithTokenWithoutRole(MockHttpServletRequestBuilder request) {
    return performWithToken(request, tokenConfig.getValueWithoutRole());
  }

  @SneakyThrows
  private ResultActions performWithToken(MockHttpServletRequestBuilder request, String token) {
    return mockMvc.perform(request.header(tokenConfig.getName(), token));
  }

  protected void mockValidationValidFormData(String data, String processInstanceId) {
    mockValidationFormData(data, processInstanceId, "{}", 200);
  }

  protected void mockValidationFormData(String data, String processInstanceId, String responseBody,
      int status) {
    var formDataBody =
        String.format("{\"data\":%s,\"processInstanceId\":\"%s\"}", data, processInstanceId);
    mockRequest(formProviderServer, StubRequest.builder()
        .method(HttpMethod.POST)
        .path(urlPathEqualTo("/api/form-submissions/testFormKey/validate"))
        .requestBody(equalTo(formDataBody))
        .status(status)
        .responseBody(responseBody)
        .responseHeaders(Map.of("Content-Type", List.of("application/json")))
        .build());
  }

  protected void mockOfficerDigitalSignature(int status, String responseBody) {
    mockDigitalSignature("/api/esignature/officer/verify", null, status, responseBody);
  }

  protected void mockCitizenDigitalSignature(ContentPattern<String> requestBody, int status,
      String responseBody) {
    mockDigitalSignature("/api/esignature/citizen/verify", requestBody, status, responseBody);
  }

  protected void mockDigitalSignature(String path, ContentPattern<String> requestBody, int status,
      String responseBody) {
    mockRequest(digitalSignatureService, StubRequest.builder()
        .method(HttpMethod.POST)
        .requestBody(requestBody)
        .path(urlPathEqualTo(path))
        .status(status)
        .responseBody(responseBody)
        .responseHeaders(Map.of("Content-Type", List.of("application/json")))
        .build());
  }

  protected <T> T performForObjectAsCitizenWithStatus(MockHttpServletRequestBuilder request,
      Class<T> tClass, ResultMatcher resultMatcher) {
    return performForObjectWithStatus(performWithTokenCitizenRole(request), tClass,
        resultMatcher);
  }
}
