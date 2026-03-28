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

package contracts.task.claimTask

import org.springframework.cloud.contract.spec.Contract

Contract.make {
  name "claimTaskById409"
  description "should throw 409 if user-task already assigned"

  request {
    urlPath "/user-task-management/api/task/testId409/claim"
    method POST()
    headers {
      header("x-access-token", "testToken")
    }
  }

  response {
    status CONFLICT()
    body(
        traceId: 'traceId',
        code: '409 CONFLICT',
        message: '409 message',
        messageKey: 'user-task.already-assigned',
        messageParameters: [
          userTaskId: 'userTask'
        ]
    )
  }
}