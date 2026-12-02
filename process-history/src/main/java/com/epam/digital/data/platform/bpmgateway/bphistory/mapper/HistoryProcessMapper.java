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

package com.epam.digital.data.platform.bpmgateway.bphistory.mapper;

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.i18n.HistoryProcessInstanceStatusMessageTitle;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.ProcessInstanceStatus;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.HistoryProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.RuntimeProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.ReadOnlyBpmHistoryProcess;
import com.epam.digital.data.platform.starter.security.SystemRole;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.mapstruct.Context;
import org.mapstruct.IterableMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface HistoryProcessMapper {

  List<HistoryProcess> toDtoList(List<ReadOnlyBpmHistoryProcess> bpmHistoryProcesses);

  HistoryProcess toDto(ReadOnlyBpmHistoryProcess bpmHistoryProcess);

  @IterableMapping(qualifiedByName = "toHistoryProcessModel")
  List<HistoryProcessResponse> toModelList(List<HistoryProcess> bpmHistoryProcesses,
      @Context SystemRole systemRole);

  @Named("toHistoryProcessModel")
  @Mapping(target = "status.code", source = "bpmHistoryProcessDto",
      qualifiedByName = "toHistoryStatusCode")
  @Mapping(target = "status.title", source = "bpmHistoryProcessDto")
  HistoryProcessResponse toModel(HistoryProcess bpmHistoryProcessDto,
      @Context SystemRole systemRole);

  @IterableMapping(qualifiedByName = "toHistoryProcessModel")
  List<RuntimeProcessResponse> toRuntimeModelList(List<HistoryProcess> bpmHistoryProcesses,
      @Context SystemRole systemRole);

  @Named("toHistoryProcessModel")
  @Mapping(target = "status.code", source = "state")
  @Mapping(target = "status.title", source = "bpmHistoryProcessDto")
  RuntimeProcessResponse toRuntimeModel(HistoryProcess bpmHistoryProcessDto,
      @Context SystemRole systemRole);

  default String toStatusTitle(HistoryProcess bpmHistoryProcessDto,
      @Context SystemRole systemRole) {
    var state = bpmHistoryProcessDto.getState();
    if (ProcessInstanceStatus.EXTERNALLY_TERMINATED.name().equals(state)) {
      return HistoryProcessInstanceStatusMessageTitle.EXTERNALLY_TERMINATED.getMessageKey();
    }

    if (ProcessInstanceStatus.COMPLETED.name().equals(state)) {
      return Objects.requireNonNullElseGet(bpmHistoryProcessDto.getCompletionResult(),
          HistoryProcessInstanceStatusMessageTitle.COMPLETED::getMessageKey);
    }

    var messageTitle = HistoryProcessInstanceStatusMessageTitle.from(
        bpmHistoryProcessDto.getState(),
        systemRole);

    return Objects.isNull(messageTitle) ? null : messageTitle.getMessageKey();
  }

  /**
   * Status code of a process in the history list. A {@code COMPLETED} process gets the code of
   * its outcome when the completion result (the text a BPMN sets through
   * {@code defineBusinessProcessStatusDelegate}) is one of {@link #COMPLETION_RESULT_CODES},
   * compared ignoring case and surrounding spaces. Any other process keeps its state as the code.
   */
  @Named("toHistoryStatusCode")
  default ProcessInstanceStatus toHistoryStatusCode(HistoryProcess bpmHistoryProcessDto) {
    var state = bpmHistoryProcessDto.getState();
    if (state == null) {
      return null;
    }
    var stateCode = ProcessInstanceStatus.valueOf(state);
    var completionResult = bpmHistoryProcessDto.getCompletionResult();
    if (stateCode != ProcessInstanceStatus.COMPLETED || completionResult == null) {
      return stateCode;
    }
    return COMPLETION_RESULT_CODES.getOrDefault(
        toLowerCaseByChar(completionResult.trim()), ProcessInstanceStatus.COMPLETED);
  }

  /**
   * Lower case by single characters: unlike {@link String#toLowerCase}, it turns the Azerbaijani
   * "İ" into a plain "i", without the combining dot.
   */
  private static String toLowerCaseByChar(String value) {
    var result = new StringBuilder(value.length());
    value.chars().forEach(c -> result.append((char) Character.toLowerCase(c)));
    return result.toString();
  }

  /**
   * Completion results, in lower case, that give a completed process its own code.
   */
  Map<String, ProcessInstanceStatus> COMPLETION_RESULT_CODES = Map.ofEntries(
      Map.entry("cancelled by timeout", ProcessInstanceStatus.CANCELLED_BY_TIMEOUT),
      Map.entry("cancelled by applicant", ProcessInstanceStatus.CANCELLED_BY_APPLICANT),
      Map.entry("callback hasn't been received", ProcessInstanceStatus.CALLBACK_NOT_RECEIVED),
      // BPMNs word a rejection in several ways; every one of them is the same outcome
      Map.entry("application rejected", ProcessInstanceStatus.REJECTED),
      Map.entry("rejected", ProcessInstanceStatus.REJECTED),
      Map.entry("imtina edildi", ProcessInstanceStatus.REJECTED),
      Map.entry("your application for technopark residency has been rejected",
          ProcessInstanceStatus.REJECTED),
      Map.entry("payment was failed", ProcessInstanceStatus.PAYMENT_FAILED),
      Map.entry("terminated by user after execution error",
          ProcessInstanceStatus.TERMINATED_BY_USER_ERROR));
}
