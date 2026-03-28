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

package com.epam.digital.data.platform.bpmgateway.mapper;

import com.epam.digital.data.platform.bpms.api.dto.DdmCompletedTaskDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmCountResultDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmLightweightTaskDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmTaskDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmTaskExpandedDto;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.CountResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskLightweightResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskWithDataResponse;
import java.util.List;
import org.mapstruct.IterableMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

/**
 * The interface represents a mapper for user task entity. The interface contains a methods for
 * converting camunda task entity.The methods are implemented using the MapStruct.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserTaskDtoMapper {

  /**
   * Method for converting {@link DdmTaskDto} entity to {@link UserTaskResponse} entity
   *
   * @param dto bpms task entity
   * @return a user task entity
   */
  @Named("toUserTaskDto")
  UserTaskResponse toUserTaskDto(DdmTaskDto dto);

  @IterableMapping(qualifiedByName = "toUserTaskDto")
  List<UserTaskResponse> toUserTaskDtoList(List<DdmTaskDto> dtos);

  List<UserTaskLightweightResponse> toUserTaskLightweightResponse(List<DdmLightweightTaskDto> dtos);

  /**
   * Method for converting {@link UserTaskWithDataResponse} entity to {@link
   * UserTaskWithDataResponse} entity
   *
   * @param signableUserTaskDto bpms task entity
   * @return a user task entity that can be signed
   */
  UserTaskWithDataResponse toSignableDataUserTaskDto(DdmTaskExpandedDto signableUserTaskDto);

  CountResponse toCountResponse(DdmCountResultDto dto);

  CompletedTaskResponse toCompletedTaskResponse(DdmCompletedTaskDto dto);
}
