/*
 * Copyright 2021 EPAM Systems.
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

import com.epam.digital.data.platform.bpmgateway.model.response.CountResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.ProcessDefinitionResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.StartProcessInstanceResponse;
import com.epam.digital.data.platform.bpms.api.dto.CountResultDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmProcessDefinitionDto;
import com.epam.digital.data.platform.bpms.api.dto.ProcessInstanceDto;
import java.util.List;
import org.mapstruct.IterableMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

/**
 * This interface defines the mapping methods for converting entities related to process definitions.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ProcessDefinitionMapper {

  /**
   * Converts a CountResultDto object to a CountResponse object.
   *
   * @param dto the CountResultDto object to be converted
   * @return the converted CountResponse object
   */
  CountResponse toCountResponse(CountResultDto dto);

  /**
   * Converts a DdmProcessDefinitionDto object to a ProcessDefinitionResponse object.
   *
   * @param dto the DdmProcessDefinitionDto object to be converted
   * @return the converted ProcessDefinitionResponse object
   */
  @Named("toProcessDefinitionResponse")
  ProcessDefinitionResponse toProcessDefinitionResponse(DdmProcessDefinitionDto dto);

  /**
   * Converts a list of DdmProcessDefinitionDto objects to a list of ProcessDefinitionResponse objects.
   *
   * @param dtos the list of DdmProcessDefinitionDto objects to be converted
   * @return the converted list of ProcessDefinitionResponse objects
   */
  @IterableMapping(qualifiedByName = "toProcessDefinitionResponse")
  List<ProcessDefinitionResponse> toProcessDefinitionResponseList(
      List<DdmProcessDefinitionDto> dtos);

  /**
   * Method for converting camunda {@link ProcessInstanceDto} entity to {@link
   * StartProcessInstanceResponse} entity.
   *
   * @param processInstanceDto camunda process instance.
   * @return started process instance.
   */
  @Mapping(source = "definitionId", target = "processDefinitionId")
  StartProcessInstanceResponse toStartProcessInstanceResponse(
      ProcessInstanceDto processInstanceDto);
}
