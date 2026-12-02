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

package com.epam.digital.data.platform.bpmgateway.bphistory.repository;

import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.ReadOnlyBpmHistoryProcess;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.ListPagingAndSortingRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ReadOnlyHistoryProcessRepository extends
    ListPagingAndSortingRepository<ReadOnlyBpmHistoryProcess, String> {

  List<ReadOnlyBpmHistoryProcess> findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(
      String startUserId, Set<String> stateIn, Pageable pageable);

  List<ReadOnlyBpmHistoryProcess> findAllByProcessInstanceIdIn(Set<String> processInstanceIdIn);

  long countByStartUserIdAndStateIn(String startUserId, Set<String> stateIn);

  Optional<ReadOnlyBpmHistoryProcess> findFirstByProcessInstanceIdAndStartUserId(String processInstanceId,
                                                                                 String startUserId);

  boolean existsByProcessInstanceIdAndStartUserId(String processInstanceId, String startUserId);
}
