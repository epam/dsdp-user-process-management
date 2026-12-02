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
import com.epam.digital.data.platform.bpmgateway.controller.swagger.OpenApiConfig;
import com.epam.digital.data.platform.bpmgateway.exception.LegalRepresentativeAuthorizationException;
import com.epam.digital.data.platform.settings.api.dto.CreateDelegationRequest;
import com.epam.digital.data.platform.settings.api.dto.DelegationDto;
import com.epam.digital.data.platform.settings.api.dto.EmployeeLookupRequest;
import com.epam.digital.data.platform.settings.api.dto.ServiceCatalogItemDto;
import com.epam.digital.data.platform.settings.api.dto.UpdateServiceRequest;
import com.epam.digital.data.platform.settings.client.BpSettingsClient;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeAnySystemRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Thin proxy that forwards delegation management requests from the frontend
 * to bp-settings-service. Contains no business logic — authorization and
 * organization ID scoping are enforced entirely inside bp-settings-service.
 *
 * <p>bp-settings-service is not accessible via Kong directly; this controller
 * is the only external entry point for delegation CRUD operations.
 *
 * <p>Error responses are produced by bp-settings-service and passed through
 * as-is; the proxy only adds the legalRepresentative check (403).
 */
@SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME)
@RequiredArgsConstructor
@RestController
@PreAuthorizeAnySystemRole
@RequestMapping("/user-process-management/api/delegations")
@Tag(description = "Delegation management proxy Rest API", name = "bp-settings-proxy-api")
public class BpSettingsProxyController {

  private final JwtInfoProvider jwtInfoProvider;
  private final BpSettingsClient bpSettingsClient;

  @Operation(
    summary = "Identify employee by PIN and ID card serial number",
    description = """
      Resolves the employee's full name from the provided PIN and ID card \
      serial number by delegating to bp-settings-service, which calls the integration-outbound-gateway \
      getIdCardList endpoint. \
      If the employee is already persisted for this organization ID with a matching document number, \
      the stored record is returned without a Bridge call. If the document number differs, \
      the Bridge is called and the record is updated in place. If no record exists at all, \
      the Bridge is called and a transient response is returned — the delegation id will be null \
      until a delegation is actually created.""",
    parameters = @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
      description = "Director's access token (JWT)", required = true,
      schema = @Schema(type = "string")),
    requestBody = @RequestBody(
      description = "Employee PIN and ID card serial number",
      required = true,
      content = @Content(schema = @Schema(implementation = EmployeeLookupRequest.class),
        examples = @ExampleObject(name = "Employee lookup request", value = """
          {
            "pin": "12345678901",
            "documentNumber": "AO123456"
          }"""))
    )
  )
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Employee identified — delegation record returned",
      content = @Content(schema = @Schema(implementation = DelegationDto.class),
        examples = @ExampleObject(name = "Employee identified", value = """
          {
            "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
            "employeePin": "12345678901",
            "employeeFullName": "John Petrov Ivanovich",
            "documentNumber": "AO123456",
            "services": [],
            "lastUpdatedByName": "Ivan Ivanov",
            "updatedAt": "2026-09-01T10:30:00Z"
          }"""))),
    @ApiResponse(responseCode = "400", description = "Request body validation failed — PIN or document number is missing or malformed",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Validation error", value = """
          "Field 'pin' must not be blank" """))),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "404", description = "No active ID card found in Digital Bridge for the given PIN / document number pair",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Not found", value = """
          "Employee not found for PIN: 12345678901, document: AO123456" """))),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service or integration-outbound-gateway is unavailable or returned an unexpected response",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Upstream error", value = """
          "Digital Bridge service unavailable" """)))
  })
  @PostMapping("/employee-lookup")
  public ResponseEntity<DelegationDto> lookupEmployee(
    @Valid @org.springframework.web.bind.annotation.RequestBody EmployeeLookupRequest request) {
    requireLegalRepresentative();
    return ResponseEntity.ok(bpSettingsClient.lookupEmployee(request));
  }

  @Operation(
    summary = "List delegations for the authenticated director (paginated)",
    description = """
      Returns a page of delegation records that belong to the director's company (organization ID). \
      Each delegation includes the delegated employee's details, the director who last \
      modified it, and the list of granted services with their validity periods. \
      Returns an empty page if no delegations exist yet.""",
    parameters = {
      @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
        description = "Director's access token (JWT)", required = true,
        schema = @Schema(type = "string")),
      @Parameter(in = ParameterIn.QUERY, name = "page",
        description = "Zero-based page index", required = false,
        schema = @Schema(type = "integer", defaultValue = "0")),
      @Parameter(in = ParameterIn.QUERY, name = "size",
        description = "Page size", required = false,
        schema = @Schema(type = "integer", defaultValue = "20")),
      @Parameter(in = ParameterIn.QUERY, name = "sort",
        description = "Sorting criteria in the format: property,(asc|desc)", required = false,
        schema = @Schema(type = "string", example = "updatedAt,desc"))
    }
  )
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Page of delegations (may be empty)",
      content = @Content(schema = @Schema(implementation = Page.class),
        examples = @ExampleObject(name = "Page of delegations", value = """
          {
            "content": [
              {
                "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
                "employeePin": "12345678901",
                "employeeFullName": "John Petrov Ivanovich",
                "documentNumber": "AO123456",
                "services": [
                  {
                    "serviceId": "service-001",
                    "serviceName": "Passport Issue",
                    "startDate": "2026-09-01T00:00:00Z",
                    "endDate": "2026-12-31T23:59:59Z"
                  }
                ],
                "lastUpdatedByName": "Ivan Ivanov",
                "updatedAt": "2026-09-01T10:45:30Z"
              }
            ],
            "totalElements": 1,
            "totalPages": 1,
            "number": 0,
            "size": 10,
            "numberOfElements": 1,
            "first": true,
            "last": true,
            "empty": false
          }"""))),
    @ApiResponse(responseCode = "400", description = "Invalid pagination or sorting parameters",
      content = @Content),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service is unavailable",
      content = @Content)
  })
  @GetMapping
  public ResponseEntity<Page<DelegationDto>> getDelegations(@Parameter(hidden = true) Pageable pageable) {
    requireLegalRepresentative();
    return ResponseEntity.ok(bpSettingsClient.getDelegations(pageable));
  }

  @Operation(
    summary = "Get a delegation by ID",
    description = """
      Returns the full delegation record for the given UUID, including the employee \
      details, the director who last modified the record, and all granted services with \
      their start/end dates. The delegation must belong to the director's company (organization ID); \
      otherwise 404 is returned.""",
    parameters = {
      @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
        description = "Director's access token (JWT)", required = true,
        schema = @Schema(type = "string")),
      @Parameter(in = ParameterIn.PATH, name = "delegationId",
        description = "Delegation UUID", required = true,
        schema = @Schema(type = "string", format = "uuid"))
    }
  )
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Delegation found",
      content = @Content(schema = @Schema(implementation = DelegationDto.class),
        examples = @ExampleObject(name = "Delegation", value = """
          {
            "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
            "employeePin": "12345678901",
            "employeeFullName": "John Petrov Ivanovich",
            "documentNumber": "AO123456",
            "services": [
              {
                "serviceId": "service-001",
                "serviceName": "Passport Issue",
                "startDate": "2026-09-01T00:00:00Z",
                "endDate": "2026-12-31T23:59:59Z"
              }
            ],
            "lastUpdatedByName": "Ivan Ivanov",
            "updatedAt": "2026-09-01T10:45:30Z"
          }"""))),
    @ApiResponse(responseCode = "400", description = "delegationId is not a valid UUID",
      content = @Content),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "404", description = "Delegation not found, or it belongs to another company",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Not found", value = """
          "Delegation not found: f47ac10b-58cc-4372-a567-0e02b2c3d479" """))),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service is unavailable",
      content = @Content)
  })
  @GetMapping("/{delegationId}")
  public ResponseEntity<DelegationDto> getDelegationById(@PathVariable UUID delegationId) {
    requireLegalRepresentative();
    return ResponseEntity.ok(bpSettingsClient.getDelegationById(delegationId));
  }

  @Operation(
    summary = "Get the delegatable service catalog for a delegation",
    description = """
      Returns the list of services that can be delegated to the employee under this \
      delegation, filtered by the director's role visibility, and enriched with the \
      employee's current per-service state (enabled/disabled, start/end dates). \
      Services with generallyAvailable=true are excluded, since they require no delegation.""",
    parameters = {
      @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
        description = "Director's access token (JWT)", required = true,
        schema = @Schema(type = "string")),
      @Parameter(in = ParameterIn.PATH, name = "delegationId",
        description = "Delegation UUID", required = true,
        schema = @Schema(type = "string", format = "uuid"))
    }
  )
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Service catalog returned (may be empty)",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = ServiceCatalogItemDto.class)),
        examples = @ExampleObject(name = "Service catalog", value = """
          [
            {
              "serviceId": "SRV-001",
              "serviceName": "Passport Issue",
              "serviceDescription": "Issue of a biometric passport to citizens",
              "enabled": true,
              "startDate": "2026-09-01T00:00:00Z",
              "endDate": "2026-12-31T23:59:59Z"
            },
            {
              "serviceId": "SRV-002",
              "serviceName": "Driver License",
              "serviceDescription": "Issue and renewal of driver licenses",
              "enabled": false,
              "startDate": null,
              "endDate": null
            }
          ]"""))),
    @ApiResponse(responseCode = "400", description = "delegationId is not a valid UUID",
      content = @Content),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "404", description = "Delegation not found, or it belongs to another company",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Not found", value = """
          "Delegation not found: f47ac10b-58cc-4372-a567-0e02b2c3d479" """))),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service is unavailable",
      content = @Content)
  })
  @GetMapping("/{delegationId}/services")
  public ResponseEntity<List<ServiceCatalogItemDto>> getServiceCatalog(
    @PathVariable UUID delegationId) {
    requireLegalRepresentative();
    return ResponseEntity.ok(bpSettingsClient.getServiceCatalog(delegationId));
  }

  @Operation(
    summary = "Create a delegation for an employee",
    description = """
      Creates a new delegation record that grants the specified employee access under the \
      calling director's company organization ID. Before persisting, the employee's identity is \
      verified against Digital Bridge using the provided PIN and document number. \
      The operation is idempotent: if a delegation for this employee already exists within \
      the same company, the existing record is returned as-is with 200. \
      The newly created delegation has an empty services list — use \
      POST /{delegationId}/services to grant permissions.""",
    parameters = @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
      description = "Director's access token (JWT)", required = true,
      schema = @Schema(type = "string")),
    requestBody = @RequestBody(
      description = "Employee PIN and ID card document number",
      required = true,
      content = @Content(schema = @Schema(implementation = CreateDelegationRequest.class),
        examples = @ExampleObject(name = "Create delegation request", value = """
          {
            "pin": "12345678901",
            "documentNumber": "AO123456"
          }"""))
    )
  )
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Delegation created, or existing delegation returned if one already existed",
      content = @Content(schema = @Schema(implementation = DelegationDto.class),
        examples = @ExampleObject(name = "Delegation", value = """
          {
            "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
            "employeePin": "12345678901",
            "employeeFullName": "John Petrov Ivanovich",
            "documentNumber": "AO123456",
            "services": [],
            "lastUpdatedByName": "Ivan Ivanov",
            "updatedAt": "2026-09-01T10:45:30Z"
          }"""))),
    @ApiResponse(responseCode = "400", description = "Request body validation failed",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Validation error", value = """
          "Field 'documentNumber' must not be blank" """))),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "404", description = "Employee not found in Digital Bridge for the given PIN / document number",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Not found", value = """
          "Employee not found for PIN: 12345678901, document: AO123456" """))),
    @ApiResponse(responseCode = "409",
      description = """
        Concurrent-write conflict — another director created a delegation for the same \
        employee while this request was in flight (unique constraint on company organization ID + \
        employee). The caller should reload the delegation list and retry. \
        Response body is passed through from bp-settings-service.""",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Concurrent modification", value = """
          "Delegation was modified concurrently by another director. Reload the delegation and retry." """))),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service or integration-outbound-gateway is unavailable",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Upstream error", value = """
          "Digital Bridge service unavailable" """)))
  })
  @PostMapping
  public ResponseEntity<DelegationDto> createDelegation(
    @Valid @org.springframework.web.bind.annotation.RequestBody CreateDelegationRequest request) {
    requireLegalRepresentative();
    return ResponseEntity.ok(bpSettingsClient.createDelegation(request));
  }

  @Operation(
    summary = "Grant all delegatable services to an employee",
    description = """
      Fetches the full list of delegatable services from the service catalog (filtered by \
      the director's roles) and grants all of them to the delegation. Existing service \
      entries have their start/end dates preserved; new entries default startDate to the \
      current timestamp and endDate to null (until revoked manually). \
      The director reference on the delegation is updated to reflect the caller's identity.""",
    parameters = {
      @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
        description = "Director's access token (JWT)", required = true,
        schema = @Schema(type = "string")),
      @Parameter(in = ParameterIn.PATH, name = "delegationId",
        description = "Delegation UUID", required = true,
        schema = @Schema(type = "string", format = "uuid"))
    }
  )
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Delegation updated — full record with the resulting service list returned",
      content = @Content(schema = @Schema(implementation = DelegationDto.class),
        examples = @ExampleObject(name = "Delegation", value = """
          {
            "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
            "employeePin": "12345678901",
            "employeeFullName": "John Petrov Ivanovich",
            "documentNumber": "AO123456",
            "services": [
              {
                "serviceId": "service-001",
                "serviceName": "Passport Issue",
                "startDate": "2026-09-01T00:00:00Z",
                "endDate": null
              }
            ],
            "lastUpdatedByName": "Ivan Ivanov",
            "updatedAt": "2026-09-01T10:45:30Z"
          }"""))),
    @ApiResponse(responseCode = "400", description = "delegationId is not a valid UUID",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Validation error", value = """
          "Invalid UUID format" """))),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "404", description = "Delegation not found, or it belongs to another company",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Not found", value = """
          "Delegation not found: f47ac10b-58cc-4372-a567-0e02b2c3d479" """))),
    @ApiResponse(responseCode = "409",
      description = """
        Concurrent-write conflict — another director modified the same delegation \
        between this request's read and its write. Raised either by the @Version \
        optimistic-lock check on the Delegation row or by the (delegation_id, service_id) \
        unique constraint when both directors add the same service at the same time. \
        The caller should reload the delegation and retry. \
        Response body is passed through from bp-settings-service.""",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Concurrent modification", value = """
          "Delegation was modified concurrently by another director. Reload the delegation and retry." """))),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service is unavailable",
      content = @Content)
  })
  @PostMapping("/{delegationId}/services")
  public ResponseEntity<DelegationDto> grantAllServices(
    @PathVariable UUID delegationId,
    @Parameter(description = "Optimistic lock version from the last DelegationDto. Mismatch returns 409.")
    @RequestParam Long version) {
    requireLegalRepresentative();
    return ResponseEntity.ok(bpSettingsClient.grantAllServices(delegationId, version));
  }

  @Operation(
    summary = "Grant or update a single service permission",
    description = """
      Adds one service to the delegation or updates the validity period of that service \
      if it is already granted. Services not mentioned in this request are left unchanged. \
      If startDate is omitted, it defaults to the current timestamp for a newly granted \
      service and is left unchanged for a service that is already granted. \
      Both startDate and endDate are optional — an empty body ({}) grants the service \
      starting now with no expiry.""",
    parameters = {
      @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
        description = "Director's access token (JWT)", required = true,
        schema = @Schema(type = "string")),
      @Parameter(in = ParameterIn.PATH, name = "delegationId",
        description = "Delegation UUID", required = true,
        schema = @Schema(type = "string", format = "uuid")),
      @Parameter(in = ParameterIn.PATH, name = "serviceId",
        description = "Business identifier of the service to grant or update", required = true,
        schema = @Schema(type = "string"), example = "passport-issue")
    },
    requestBody = @RequestBody(
      description = "Service validity period (both fields optional)",
      required = true,
      content = @Content(schema = @Schema(implementation = UpdateServiceRequest.class),
        examples = @ExampleObject(name = "Update service request", value = """
          {
            "startDate": "2026-09-01T00:00:00Z",
            "endDate": "2026-12-31T23:59:59Z"
          }"""))
    )
  )
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Service granted or updated — full delegation record returned",
      content = @Content(schema = @Schema(implementation = DelegationDto.class),
        examples = @ExampleObject(name = "Delegation", value = """
          {
            "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
            "employeePin": "12345678901",
            "employeeFullName": "John Petrov Ivanovich",
            "documentNumber": "AO123456",
            "services": [
              {
                "serviceId": "service-001",
                "serviceName": "Passport Issue",
                "startDate": "2026-09-01T00:00:00Z",
                "endDate": "2026-12-31T23:59:59Z"
              }
            ],
            "lastUpdatedByName": "Ivan Ivanov",
            "updatedAt": "2026-09-01T10:45:30Z"
          }"""))),
    @ApiResponse(responseCode = "400", description = "Request body validation failed — dates are malformed",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Validation error", value = """
          "Field 'endDate' must be a future date" """))),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "404", description = "Delegation not found, or it belongs to another company",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Not found", value = """
          "Delegation not found: f47ac10b-58cc-4372-a567-0e02b2c3d479" """))),
    @ApiResponse(responseCode = "409",
      description = """
        Concurrent-write conflict — another director modified the same delegation \
        between this request's read and its write. Raised either by the @Version \
        optimistic-lock check on the Delegation row or by the (delegation_id, service_id) \
        unique constraint when both directors add the same service at the same time. \
        The caller should reload the delegation and retry. \
        Response body is passed through from bp-settings-service.""",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Concurrent modification", value = """
          "Delegation was modified concurrently by another director. Reload the delegation and retry." """))),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service is unavailable",
      content = @Content)
  })
  @PostMapping("/{delegationId}/services/{serviceId}")
  public ResponseEntity<DelegationDto> addOrUpdateService(
    @PathVariable UUID delegationId,
    @PathVariable String serviceId,
    @Valid @org.springframework.web.bind.annotation.RequestBody UpdateServiceRequest request,
    @Parameter(description = "Optimistic lock version from the last DelegationDto. Mismatch returns 409.")
    @RequestParam Long version) {
    requireLegalRepresentative();
    return ResponseEntity.ok(
      bpSettingsClient.addOrUpdateDelegationService(delegationId, serviceId, request, version));
  }

  @Operation(
    summary = "Revoke a single service from a delegation",
    description = """
      Removes one service from the employee's delegated permissions. \
      The delegation itself and all remaining services stay intact. \
      The serviceId is the business identifier of the service (the same value used when \
      granting it), not the internal row identifier.""",
    parameters = {
      @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
        description = "Director's access token (JWT)", required = true,
        schema = @Schema(type = "string")),
      @Parameter(in = ParameterIn.PATH, name = "delegationId",
        description = "Delegation UUID", required = true,
        schema = @Schema(type = "string", format = "uuid")),
      @Parameter(in = ParameterIn.PATH, name = "serviceId",
        description = "Business identifier of the service to revoke", required = true,
        schema = @Schema(type = "string"), example = "passport-issue")
    }
  )
   @ApiResponses({
  @ApiResponse(responseCode = "200", description = "Service revoked; returns the updated delegation including new version",
    content = @Content(schema = @Schema(implementation = DelegationDto.class))),
  @ApiResponse(responseCode = "400", description = "The given serviceId does not exist within this delegation",
    content = @Content(schema = @Schema(type = "string"),
      examples = @ExampleObject(name = "Bad request", value = """
        "Service 'service-001' is not granted within delegation f47ac10b-58cc-4372-a567-0e02b2c3d479" """))),
  @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
    content = @Content),
  @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
    content = @Content),
  @ApiResponse(responseCode = "404", description = "Delegation not found, or the given serviceId is not granted within this delegation",
      content = @Content(schema = @Schema(type = "string"),
      examples = @ExampleObject(name = "Not found", value = """
        "Delegation not found: f47ac10b-58cc-4372-a567-0e02b2c3d479" """))),
  @ApiResponse(responseCode = "409",
    description = """
      Concurrent-write conflict — another director modified the same delegation \
      between this request's read and its write, causing the @Version optimistic-lock \
      check on the Delegation row to fail. The caller should reload the delegation \
      and retry. Response body is passed through from bp-settings-service.""",
    content = @Content(schema = @Schema(type = "string"),
      examples = @ExampleObject(name = "Concurrent modification", value = """
        "Delegation was modified concurrently by another director. Reload the delegation and retry." """))),
  @ApiResponse(responseCode = "500", description = "Internal server error",
    content = @Content),
  @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service is unavailable",
    content = @Content)
  })
  @DeleteMapping("/{delegationId}/services/{serviceId}")
  public ResponseEntity<DelegationDto> deleteServiceFromDelegation(
    @PathVariable UUID delegationId,
    @PathVariable String serviceId,
    @Parameter(description = "Optimistic lock version from the last DelegationDto. Mismatch returns 409.")
    @RequestParam Long version) {
    requireLegalRepresentative();
    return ResponseEntity.ok(
      bpSettingsClient.deleteServiceFromDelegation(delegationId, serviceId, version));
  }

  @Operation(
    summary = "Revoke all services from a delegation",
    description = """
      Removes every granted service from the delegation in a single transaction. \
      The delegation record itself remains active with an empty services list, so the \
      employee can be granted new permissions later without being re-created.""",
    parameters = {
      @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
        description = "Director's access token (JWT)", required = true,
        schema = @Schema(type = "string")),
      @Parameter(in = ParameterIn.PATH, name = "delegationId",
        description = "Delegation UUID", required = true,
        schema = @Schema(type = "string", format = "uuid"))
    }
  )
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "All services revoked; returns the updated delegation including new version",
      content = @Content(schema = @Schema(implementation = DelegationDto.class))),
    @ApiResponse(responseCode = "400", description = "delegationId is not a valid UUID",
      content = @Content),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "404", description = "Delegation not found, or it belongs to another company",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Not found", value = """
          "Delegation not found: f47ac10b-58cc-4372-a567-0e02b2c3d479" """))),
    @ApiResponse(responseCode = "409",
      description = """
        Concurrent-write conflict — another director modified the same delegation \
        between this request's read and its write, causing the @Version optimistic-lock \
        check on the Delegation row to fail. The caller should reload the delegation \
        and retry. Response body is passed through from bp-settings-service.""",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Concurrent modification", value = """
          "Delegation was modified concurrently by another director. Reload the delegation and retry." """))),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service is unavailable",
      content = @Content)
  })
  @DeleteMapping("/{delegationId}/services")
  public ResponseEntity<DelegationDto> deleteAllServicesFromDelegation(
    @PathVariable UUID delegationId,
    @Parameter(description = "Optimistic lock version from the last DelegationDto. Mismatch returns 409.")
    @RequestParam Long version) {
    requireLegalRepresentative();
    return ResponseEntity.ok(bpSettingsClient.deleteAllServicesFromDelegation(delegationId, version));
  }

  @Operation(
    summary = "Revoke a delegation",
    description = """
      Completely removes the delegation record together with all granted service \
      permissions, revoking the employee's access. The employee record itself is preserved \
      for audit purposes and the same employee can be delegated again later. \
      The delegation cannot be restored.""",
    parameters = {
      @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
        description = "Director's access token (JWT)", required = true,
        schema = @Schema(type = "string")),
      @Parameter(in = ParameterIn.PATH, name = "delegationId",
        description = "Delegation UUID", required = true,
        schema = @Schema(type = "string", format = "uuid"))
    }
  )
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Delegation revoked",
      content = @Content),
    @ApiResponse(responseCode = "400", description = "delegationId is not a valid UUID",
      content = @Content),
    @ApiResponse(responseCode = "401", description = "Access token is absent, expired or invalid",
      content = @Content),
    @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
      content = @Content),
    @ApiResponse(responseCode = "404", description = "Delegation not found, or it belongs to another company",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Not found", value = """
          "Delegation not found: f47ac10b-58cc-4372-a567-0e02b2c3d479" """))),
    @ApiResponse(responseCode = "409",
      description = """
        Concurrent-write conflict — another director modified the same delegation \
        between this request's read and its write, causing the @Version optimistic-lock \
        check on the Delegation row to fail. The caller should reload the delegation \
        and retry. Response body is passed through from bp-settings-service.""",
      content = @Content(schema = @Schema(type = "string"),
        examples = @ExampleObject(name = "Concurrent modification", value = """
          "Delegation was modified concurrently by another director. Reload the delegation and retry." """))),
    @ApiResponse(responseCode = "500", description = "Internal server error",
      content = @Content),
    @ApiResponse(responseCode = "502", description = "Upstream bp-settings-service is unavailable",
      content = @Content)
  })
  @DeleteMapping("/{delegationId}")
  public ResponseEntity<Void> deleteDelegation(
    @PathVariable UUID delegationId,
    @Parameter(description = "Optimistic lock version from the last DelegationDto. Mismatch returns 409.")
    @RequestParam Long version) {
    requireLegalRepresentative();
    bpSettingsClient.deleteDelegation(delegationId, version);
    return ResponseEntity.noContent().build();
  }

  private void requireLegalRepresentative() {
    var claims = jwtInfoProvider.getCurrentUserClaims();
    if (!jwtInfoProvider.isLegalRepresentative(claims)) {
      throw new LegalRepresentativeAuthorizationException();
    }
  }
}
