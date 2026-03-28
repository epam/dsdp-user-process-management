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
  @Mapping(target = "status.code", source = "state")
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
}
