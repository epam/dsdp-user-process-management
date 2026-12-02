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

package com.epam.digital.data.platform.bpmgateway.config;

import com.epam.digital.data.platform.bpmgateway.controller.BpSettingsProxyController;
import org.jspecify.annotations.NonNull;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Validates raw pagination parameters and sort properties resolved by Spring. */
public class DelegationPageableResolver extends PageableHandlerMethodArgumentResolver {

  private final PageableHandlerMethodArgumentResolver delegate;

  public DelegationPageableResolver(PageableHandlerMethodArgumentResolver delegate) {
    this.delegate = delegate;
  }

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return parameter.getContainingClass() == BpSettingsProxyController.class
        && super.supportsParameter(parameter);
  }

  @NonNull
  @Override
  public Pageable resolveArgument(@NonNull MethodParameter parameter, ModelAndViewContainer container,
      @NonNull NativeWebRequest request, WebDataBinderFactory binderFactory) {
    DelegationListParameters.validatePagination(request.getParameterValues("page"),
        request.getParameterValues("size"));
    var pageable = delegate.resolveArgument(parameter, container, request, binderFactory);
    DelegationListParameters.validateSort(pageable.getSort());
    return pageable;
  }
}
