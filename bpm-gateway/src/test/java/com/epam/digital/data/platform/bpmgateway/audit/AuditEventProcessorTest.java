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

package com.epam.digital.data.platform.bpmgateway.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade;
import com.epam.digital.data.platform.bpmgateway.audit.processor.AuditEventProcessor;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.DetailedErrorResponse;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.audit.model.Status;
import com.epam.digital.data.platform.starter.audit.model.Step;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.exception.ResponseCode;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class AuditEventProcessorTest {

  @Mock
  private RestAuditEventsFacade restAuditEventsFacade;

  @InjectMocks
  private AuditEventProcessor auditEventProcessor;

  @Test
  void sendInvalidAccessTokenAudit_delegatesToFacade() {
    auditEventProcessor.sendInvalidAccessTokenAudit();

    verify(restAuditEventsFacade).auditInvalidAccessToken();
  }

  @Test
  void prepareAndSendExceptionAudit_givenDetailedErrorResponseBody_usesCodeFromDetailedError() {
    var detailedError = new DetailedErrorResponse<>();
    detailedError.setCode("SOME_CODE");
    var response = ResponseEntity.status(HttpStatus.BAD_REQUEST).body(detailedError);

    auditEventProcessor.prepareAndSendExceptionAudit(response);

    verify(restAuditEventsFacade).sendExceptionAudit(EventType.USER_ACTION, "SOME_CODE");
  }

  @Test
  void prepareAndSendExceptionAudit_givenSystemErrorDtoBody_usesCodeFromSystemErrorDto() {
    var systemErrorDto = new SystemErrorDto();
    systemErrorDto.setCode("SYSTEM_CODE");
    var response = ResponseEntity.status(HttpStatus.BAD_REQUEST).body(systemErrorDto);

    auditEventProcessor.prepareAndSendExceptionAudit(response);

    verify(restAuditEventsFacade).sendExceptionAudit(EventType.USER_ACTION, "SYSTEM_CODE");
  }

  @Test
  void prepareAndSendExceptionAudit_givenSecurityHttpStatus_sendsSecurityEventAudit() {
    var response = ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

    auditEventProcessor.prepareAndSendExceptionAudit(response);

    verify(restAuditEventsFacade).sendExceptionAudit(eq(EventType.SECURITY_EVENT), any());
  }

  @Test
  void prepareAndSendExceptionAudit_givenSecurityResponseCode_sendsSecurityEventAudit() {
    var detailedError = new DetailedErrorResponse<>();
    detailedError.setCode(ResponseCode.AUTHENTICATION_FAILED);
    var response = ResponseEntity.ok(detailedError);

    auditEventProcessor.prepareAndSendExceptionAudit(response);

    verify(restAuditEventsFacade).sendExceptionAudit(EventType.SECURITY_EVENT, ResponseCode.AUTHENTICATION_FAILED);
  }

  @Test
  void prepareAndSendRestAudit_whenOperationSucceeds_sendsBeforeAndAfterWithSuccess() throws Throwable {
    var joinPoint = mockJoinPoint("testMethod");
    var expectedResult = "operation result";
    when(joinPoint.proceed()).thenReturn(expectedResult);

    var result = auditEventProcessor.prepareAndSendRestAudit(joinPoint, "TEST_ACTION");

    assertThat(result).isEqualTo(expectedResult);
    verify(restAuditEventsFacade).sendRestAudit(
        eq(EventType.USER_ACTION), eq("testMethod"), eq("TEST_ACTION"), eq(Step.BEFORE.name()), eq(null), eq(null), any());
    verify(restAuditEventsFacade).sendRestAudit(
        eq(EventType.USER_ACTION), eq("testMethod"), eq("TEST_ACTION"), eq(Step.AFTER.name()), eq(Status.SUCCESS.name()), eq(expectedResult), any());
    verify(restAuditEventsFacade, times(2)).sendRestAudit(any(), any(), any(), any(), any(), any(), any());
  }

  @Test
  void prepareAndSendRestAudit_whenOperationFails_sendsBeforeAndAfterWithFailure() throws Throwable {
    var joinPoint = mockJoinPoint("testMethod");
    var expectedException = new RuntimeException("Test exception");
    when(joinPoint.proceed()).thenThrow(expectedException);

    var thrownException = assertThrows(RuntimeException.class,
        () -> auditEventProcessor.prepareAndSendRestAudit(joinPoint, "TEST_ACTION"));

    assertThat(thrownException).isEqualTo(expectedException);
    verify(restAuditEventsFacade).sendRestAudit(
        eq(EventType.USER_ACTION), eq("testMethod"), eq("TEST_ACTION"), eq(Step.BEFORE.name()), eq(null), eq(null), any());
    verify(restAuditEventsFacade).sendRestAudit(
        eq(EventType.USER_ACTION), eq("testMethod"), eq("TEST_ACTION"), eq(Step.AFTER.name()), eq(Status.FAILURE.name()), eq(null), any());
    verify(restAuditEventsFacade, times(2)).sendRestAudit(any(), any(), any(), any(), any(), any(), any());
  }

  private ProceedingJoinPoint mockJoinPoint(String methodName) {
    var joinPoint = mock(ProceedingJoinPoint.class);
    var signature = mock(Signature.class);
    when(signature.getName()).thenReturn(methodName);
    when(joinPoint.getSignature()).thenReturn(signature);
    return joinPoint;
  }

}
