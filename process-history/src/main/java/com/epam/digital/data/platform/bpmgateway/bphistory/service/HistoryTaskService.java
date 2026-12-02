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

package com.epam.digital.data.platform.bpmgateway.bphistory.service;

import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryTaskMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.BpmHistoryTaskDto;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.ReadOnlyHistoryProcessRepository;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.HistoryTaskRepository;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.ReadOnlyBpmHistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.BpmHistoryTask;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class HistoryTaskService {

  private final ReadOnlyHistoryProcessRepository processRepository;
  private final HistoryTaskRepository repository;
  private final HistoryTaskMapper mapper;

  public List<BpmHistoryTaskDto> getHistoryTasks(String assignee, Pageable pageable) {
   log.debug("Selecting user finished tasks");
    var bpmHistoryTasks = repository.findAllByAssigneeAndEndTimeIsNotNull(assignee, pageable);
    log.trace("Found {} tasks", bpmHistoryTasks.size());

    var businessKeys = getProcessInstanceBusinessKeys(bpmHistoryTasks);
    log.trace("Found {} process instance business keys", businessKeys.size());

    log.debug("Found {} finished tasks for user", bpmHistoryTasks.size());
    return mapper.toDtoList(bpmHistoryTasks, businessKeys);
  }

  private Map<String, String> getProcessInstanceBusinessKeys(List<BpmHistoryTask> bpmHistoryTasks) {
    var processInstanceIds = bpmHistoryTasks.stream()
        .map(BpmHistoryTask::getRootProcessInstanceId)
        .collect(Collectors.toSet());

    return processRepository.findAllByProcessInstanceIdIn(processInstanceIds).stream()
        .filter(bpmHistoryProcess -> Objects.nonNull(bpmHistoryProcess.getBusinessKey()))
        .collect(Collectors.toMap(ReadOnlyBpmHistoryProcess::getProcessInstanceId,
            ReadOnlyBpmHistoryProcess::getBusinessKey));
  }
}