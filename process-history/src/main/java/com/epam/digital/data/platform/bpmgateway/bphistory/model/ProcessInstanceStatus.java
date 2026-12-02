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

package com.epam.digital.data.platform.bpmgateway.bphistory.model;

public enum ProcessInstanceStatus {
  ACTIVE,
  PENDING,
  SUSPENDED,

  COMPLETED,
  EXTERNALLY_TERMINATED,
  INTERNALLY_TERMINATED,

  /*
   * Outcomes of a COMPLETED process. They are never stored as a process state: the history list
   * derives them from the completion result the BPMN set, so the client can pick a colour from
   * the code alone.
   */
  CANCELLED_BY_TIMEOUT,
  CANCELLED_BY_APPLICANT,
  CALLBACK_NOT_RECEIVED,
  REJECTED,
  PAYMENT_FAILED,
  TERMINATED_BY_USER_ERROR
}
