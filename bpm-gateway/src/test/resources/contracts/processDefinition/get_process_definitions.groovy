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

package contracts.processDefinition

import org.springframework.cloud.contract.spec.Contract

Contract.make {
  description "should return user-process list"

  request {
    url "/user-process-management/api/process-definition"
    method GET()
  }

  response {
    status OK()
    headers {
      contentType applicationJson()
    }
    body([
        [
            id       : "id1",
            key      : "key1",
            name     : "name1",
            suspended: false,
            formKey  : "formKey1"
        ],
        [
            id       : "id2",
            key      : "key2",
            name     : "name2",
            suspended: true,
            formKey  : "formKey2"
        ]
    ])
  }
}