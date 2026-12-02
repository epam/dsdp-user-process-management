/*
 * Copyright 2021 EPAM Systems.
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

package com.epam.digital.data.platform.bpmgateway.mapper;

import com.epam.digital.data.platform.bpmgateway.model.UserMetadata;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface RestControllerMapper {

  @Mapping(target = "accessToken", expression = "java(httpHeaders.getFirst(\"X-Access-Token\"))")
  @Mapping(target = "preferredLanguages", source = "acceptLanguageAsLocales")
  UserMetadata toUserMetadata(HttpHeaders httpHeaders);

  @Mapping(target = "accessToken", source = "authentication.credentials")
  @Mapping(target = "userName", expression = "java(authentication.getName())")
  @Mapping(target = "preferredLanguages", source = "acceptLanguageAsLocales")
  UserMetadata toUserMetadata(Authentication authentication, List<Locale> acceptLanguageAsLocales);

  default String toAccessToken(Object credentials) {
    if (Objects.nonNull(credentials)) {
      return credentials.toString();
    }
    return null;
  }

}
