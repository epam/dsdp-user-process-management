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

package com.epam.digital.data.platform.bpmgateway.audit.aspect;

import com.epam.digital.data.platform.bpmgateway.audit.annotation.AuditableController;
import com.epam.digital.data.platform.bpmgateway.audit.processor.AuditEventProcessor;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Aspect
@Component
@RequiredArgsConstructor
public class ControllerAuditAspect {

  private final AuditEventProcessor processor;

  @Pointcut("@annotation(com.epam.digital.data.platform.bpmgateway.audit.annotation.AuditableException)")
  public void exceptionHandlerPointcut() {
  }

  @AfterReturning(pointcut = "exceptionHandlerPointcut()", returning = "response")
  void exceptionAudit(ResponseEntity<?> response) {
    processor.prepareAndSendExceptionAudit(response);
  }

  @Around("@annotation(auditableController)")
  public Object controllerAudit(ProceedingJoinPoint joinPoint, AuditableController auditableController) throws Throwable {
    return processor.prepareAndSendRestAudit(joinPoint, auditableController.action().name());
  }

  @AfterThrowing(pointcut = "execution(* com.epam.digital.data.platform.starter.security.jwt.TokenParser.parseClaims(..))",
      throwing = "ex")
  void auditInvalidToken(JwtParsingException ex) {
    processor.sendInvalidAccessTokenAudit();
  }
}
