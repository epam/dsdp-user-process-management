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

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.ProcessInstanceStatus;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.ReadOnlyHistoryProcessRepository;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class HistoryProcessService {

  private static final Set<String> FINISHED_PROCESS_STATES = Set.of(
      ProcessInstanceStatus.COMPLETED.name(),
      ProcessInstanceStatus.EXTERNALLY_TERMINATED.name()
  );
  private static final Set<String> UNFINISHED_PROCESS_STATES = Set.of(
      ProcessInstanceStatus.ACTIVE.name(),
      ProcessInstanceStatus.PENDING.name(),
      ProcessInstanceStatus.SUSPENDED.name()
  );

  private final ReadOnlyHistoryProcessRepository readOnlyRepository;
  private final HistoryProcessMapper mapper;

  public List<HistoryProcess> getCompletedHistoryProcesses(String startUserId,
      Pageable pageable) {
    var historyProcesses = readOnlyRepository.findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(
        startUserId, FINISHED_PROCESS_STATES, pageable);
    return mapper.toDtoList(historyProcesses);
  }

  public List<HistoryProcess> getUncompletedHistoryProcesses(String startUserId, Pageable pageable) {
    var historyProcesses = readOnlyRepository.findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(
        startUserId, UNFINISHED_PROCESS_STATES, pageable);
    return mapper.toDtoList(historyProcesses);
  }

  public HistoryProcess getHistoryProcessById(String id) {
    log.debug("Fetching history process by id: {}", id);
    var historyProcess = readOnlyRepository.findAllByProcessInstanceIdIn(Set.of(id))
        .stream().findFirst().orElse(null);
    log.debug("History process found: {}", historyProcess != null);
    return mapper.toDto(historyProcess);
  }

  public long countUncompletedHistoryProcesses(String startUserId) {
    log.info("Counting active process instances");
    var count = readOnlyRepository.countByStartUserIdAndStateIn(startUserId, UNFINISHED_PROCESS_STATES);
    log.info("Counted {} active process instances", count);
    return count;
  }
}
