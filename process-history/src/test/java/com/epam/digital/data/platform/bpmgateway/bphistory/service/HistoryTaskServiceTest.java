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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryTaskMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.BpmHistoryTaskDto;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.HistoryTaskRepository;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.ReadOnlyHistoryProcessRepository;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.BpmHistoryTask;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.ReadOnlyBpmHistoryProcess;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class HistoryTaskServiceTest {

  private static final String ASSIGNEE = "user-123";

  @Mock
  private ReadOnlyHistoryProcessRepository processRepository;
  @Mock
  private HistoryTaskRepository repository;
  @Mock
  private HistoryTaskMapper mapper;

  @InjectMocks
  private HistoryTaskService service;

  // ── getHistoryTasks ───────────────────────────────────────────────────────

  @Test
  void getHistoryTasks_shouldReturnEmptyList_whenNoTasksFound() {
    var pageable = PageRequest.of(0, 20);
    doReturn(List.of()).when(repository)
        .findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
    doReturn(List.of()).when(mapper).toDtoList(eq(List.of()), any());

    var result = service.getHistoryTasks(ASSIGNEE, pageable);

    assertThat(result).isEmpty();
  }

  @Test
  void getHistoryTasks_shouldReturnMappedDtos() {
    var pageable = PageRequest.of(0, 20);
    var task = task("task-1", "proc-inst-1", "root-1");
    var dto = BpmHistoryTaskDto.builder().activityInstanceId("task-1").build();

    doReturn(List.of(task)).when(repository)
        .findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
    doReturn(List.of()).when(processRepository)
        .findAllByProcessInstanceIdIn(any());
    doReturn(List.of(dto)).when(mapper).toDtoList(any(), any());

    var result = service.getHistoryTasks(ASSIGNEE, pageable);

    assertThat(result).containsExactly(dto);
  }

  @Test
  void getHistoryTasks_shouldPassAssigneeAndPageableToRepository() {
    var pageable = PageRequest.of(2, 5);
    doReturn(List.of()).when(repository)
        .findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
    doReturn(List.of()).when(mapper).toDtoList(any(), any());

    service.getHistoryTasks(ASSIGNEE, pageable);

    verify(repository).findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
  }

  @Test
  void getHistoryTasks_shouldDeduplicateRootProcessInstanceIds() {
    var pageable = PageRequest.of(0, 20);
    // two tasks with the same rootProcessInstanceId
    var task1 = task("task-1", "proc-1", "root-X");
    var task2 = task("task-2", "proc-2", "root-X");

    doReturn(List.of(task1, task2)).when(repository)
        .findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
    doReturn(List.of()).when(processRepository)
        .findAllByProcessInstanceIdIn(any());
    doReturn(List.of()).when(mapper).toDtoList(any(), any());

    service.getHistoryTasks(ASSIGNEE, pageable);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Set<String>> idsCaptor = ArgumentCaptor.forClass(Set.class);
    verify(processRepository).findAllByProcessInstanceIdIn(idsCaptor.capture());
    assertThat(idsCaptor.getValue()).containsExactly("root-X");
  }

  @Test
  void getHistoryTasks_shouldCollectAllRootProcessInstanceIds() {
    var pageable = PageRequest.of(0, 20);
    var task1 = task("task-1", "proc-1", "root-A");
    var task2 = task("task-2", "proc-2", "root-B");

    doReturn(List.of(task1, task2)).when(repository)
        .findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
    doReturn(List.of()).when(processRepository)
        .findAllByProcessInstanceIdIn(any());
    doReturn(List.of()).when(mapper).toDtoList(any(), any());

    service.getHistoryTasks(ASSIGNEE, pageable);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Set<String>> idsCaptor = ArgumentCaptor.forClass(Set.class);
    verify(processRepository).findAllByProcessInstanceIdIn(idsCaptor.capture());
    assertThat(idsCaptor.getValue()).containsExactlyInAnyOrder("root-A", "root-B");
  }

  @Test
  void getHistoryTasks_shouldExcludeProcessesWithNullBusinessKey() {
    var pageable = PageRequest.of(0, 20);
    var task = task("task-1", "proc-1", "root-1");

    var processWithNullKey = process("root-1", null);

    doReturn(List.of(task)).when(repository)
        .findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
    doReturn(List.of(processWithNullKey)).when(processRepository)
        .findAllByProcessInstanceIdIn(any());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, String>> businessKeysCaptor = ArgumentCaptor.forClass(Map.class);
    doReturn(List.of()).when(mapper).toDtoList(any(), businessKeysCaptor.capture());

    service.getHistoryTasks(ASSIGNEE, pageable);

    // process with null businessKey must not appear in the map
    assertThat(businessKeysCaptor.getValue()).isEmpty();
  }

  @Test
  void getHistoryTasks_shouldPassCorrectBusinessKeysToMapper() {
    var pageable = PageRequest.of(0, 20);
    var task1 = task("task-1", "proc-1", "root-A");
    var task2 = task("task-2", "proc-2", "root-B");

    var processA = process("root-A", "business-key-A");
    var processB = process("root-B", null);          // null — excluded
    var processC = process("root-C", "business-key-C"); // not referenced by any task

    doReturn(List.of(task1, task2)).when(repository)
        .findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
    doReturn(List.of(processA, processB, processC)).when(processRepository)
        .findAllByProcessInstanceIdIn(any());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, String>> keysCaptor = ArgumentCaptor.forClass(Map.class);
    doReturn(List.of()).when(mapper).toDtoList(any(), keysCaptor.capture());

    service.getHistoryTasks(ASSIGNEE, pageable);

    // only processA survives (non-null businessKey); processB excluded (null key)
    // processC also included even though no task referenced it — that's fine, mapper ignores it
    assertThat(keysCaptor.getValue())
        .containsEntry("root-A", "business-key-A")
        .containsEntry("root-C", "business-key-C")
        .doesNotContainKey("root-B");
  }

  @Test
  void getHistoryTasks_shouldPassTaskListToMapper() {
    var pageable = PageRequest.of(0, 20);
    var task = task("task-1", "proc-1", "root-1");

    doReturn(List.of(task)).when(repository)
        .findAllByAssigneeAndEndTimeIsNotNull(ASSIGNEE, pageable);
    doReturn(List.of()).when(processRepository)
        .findAllByProcessInstanceIdIn(any());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<BpmHistoryTask>> tasksCaptor = ArgumentCaptor.forClass(List.class);
    doReturn(List.of()).when(mapper).toDtoList(tasksCaptor.capture(), any());

    service.getHistoryTasks(ASSIGNEE, pageable);

    assertThat(tasksCaptor.getValue()).containsExactly(task);
  }

  // ── helpers ───────────────────────────────────────────────────────────────

  private static BpmHistoryTask task(
      String activityInstanceId, String processInstanceId, String rootProcessInstanceId) {
    var task = new BpmHistoryTask();
    task.setActivityInstanceId(activityInstanceId);
    task.setProcessInstanceId(processInstanceId);
    task.setRootProcessInstanceId(rootProcessInstanceId);
    task.setAssignee(ASSIGNEE);
    task.setStartTime(LocalDateTime.of(2026, 1, 1, 9, 0));
    task.setEndTime(LocalDateTime.of(2026, 1, 1, 10, 0));
    return task;
  }

  private static ReadOnlyBpmHistoryProcess process(String processInstanceId, String businessKey) {
    var process = new ReadOnlyBpmHistoryProcess();
    process.setProcessInstanceId(processInstanceId);
    process.setBusinessKey(businessKey);
    process.setProcessDefinitionId("def-1");
    process.setStartTime(LocalDateTime.of(2026, 1, 1, 8, 0));
    return process;
  }
}
