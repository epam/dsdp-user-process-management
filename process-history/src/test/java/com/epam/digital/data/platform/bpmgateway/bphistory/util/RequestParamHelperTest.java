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

package com.epam.digital.data.platform.bpmgateway.bphistory.util;

import com.epam.digital.data.platform.bpmgateway.bphistory.exception.SortParamWrongFormatException;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.request.LimitOffsetPageRequest;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RequestParamHelperTest {

  private final RequestParamHelper requestParamHelper = new RequestParamHelper();

  @Test
  void expectCorrectPageRequestWhenValidated() {
    var limit = 10;
    var offset = 0;
    var sort = "desc(field)";

    var actual = requestParamHelper.getPageRequest(limit, offset, sort);

    var expected = new LimitOffsetPageRequest(offset, limit, Sort.Direction.DESC, "field");
    assertThat(actual).isEqualTo(expected);
  }

  @Test
  void expectExceptionIfPageRequestIsInvalid() {
    var limit = 10;
    var offset = 0;
    var sort = "dir(field)";

    assertThrows(
        SortParamWrongFormatException.class,
        () -> requestParamHelper.getPageRequest(limit, offset, sort));
  }

  @Test
  void expectPageRequestSortedByTitleAndTime() {
    var limit = 10;
    var offset = 0;
    var sort = "asc(statusTitle)";

    var actual = requestParamHelper.getPageRequestSortedByStatusAndStartTime(limit, offset, sort);

    var expected = new LimitOffsetPageRequest(offset, limit, Sort.by(
        new Sort.Order(Sort.Direction.ASC, "statusTitle"),
        new Sort.Order(Sort.Direction.DESC, "startTime")
    ));
    assertThat(actual).isEqualTo(expected);
  }
}
