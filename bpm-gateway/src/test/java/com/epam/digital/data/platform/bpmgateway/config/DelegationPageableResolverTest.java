/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.epam.digital.data.platform.bpmgateway.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.epam.digital.data.platform.bpms.client.exception.BadRequestException;
import com.epam.digital.data.platform.bpmgateway.controller.BpSettingsProxyController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

class DelegationPageableResolverTest {
  private final PageableHandlerMethodArgumentResolver delegate =
      new PageableHandlerMethodArgumentResolver();
  private final DelegationPageableResolver resolver = new DelegationPageableResolver(delegate);

  @Test
  void supportsOnlyDelegationPageable() throws Exception {
    assertThat(resolver.supportsParameter(delegationParameter())).isTrue();
    var other = new MethodParameter(OtherController.class.getMethod("list", Pageable.class), 0);
    assertThat(resolver.supportsParameter(other)).isFalse();
  }

  @Test
  void retainsConfiguredDefaults() throws Exception {
    delegate.setFallbackPageable(PageRequest.of(2, 17));
    var pageable = resolve(new MockHttpServletRequest());
    assertThat(pageable).isEqualTo(PageRequest.of(2, 17));
  }

  @Test
  void retainsConfiguredSizeLimitAndMultipleSorts() throws Exception {
    delegate.setMaxPageSize(25);
    var request = new MockHttpServletRequest();
    request.addParameter("page", "1");
    request.addParameter("size", "100");
    request.addParameter("sort", "updatedAt,desc", "createdAt,asc");
    var pageable = resolve(request);
    assertThat(pageable).isEqualTo(PageRequest.of(1, 25,
      Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("createdAt"))));
  }

  @Test
  void rejectsInvalidRawPageBeforeDefaulting() throws Exception {
    var request = new MockHttpServletRequest();
    request.addParameter("page", "abc");
    assertThatThrownBy(() -> resolve(request))
      .isInstanceOf(BadRequestException.class);
  }

  @ParameterizedTest
  @ValueSource(strings = {"notAField,asc", "updatedAt,test", "employee.pin,asc"})
  void rejectsUnsupportedResolvedSortProperties(String sort) throws Exception {
    var request = new MockHttpServletRequest();
    request.addParameter("sort", sort);
    assertThatThrownBy(() -> resolve(request))
      .isInstanceOf(BadRequestException.class);
  }

  @Test
  void letsSpringIgnoreEmptySortComponents() throws Exception {
    var request = new MockHttpServletRequest();
    request.addParameter("sort", "updatedAt,");
    assertThat(resolve(request).getSort()).isEqualTo(Sort.by("updatedAt"));
    request.setParameter("sort", "");
    assertThat(resolve(request).getSort()).isEqualTo(Sort.unsorted());
  }

  private Pageable resolve(MockHttpServletRequest request) throws Exception {
    return resolver.resolveArgument(delegationParameter(), null, new ServletWebRequest(request), null);
  }

  private MethodParameter delegationParameter() throws Exception {
    return new MethodParameter(BpSettingsProxyController.class.getMethod("getDelegations", Pageable.class), 0);
  }

  static class OtherController {
    public void list(Pageable pageable) {
    }
  }
}
