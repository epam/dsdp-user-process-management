/*
 * Copyright 2026 EPAM Systems.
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

package com.epam.digital.data.platform.bpmgateway.auth.config;

import com.epam.digital.data.platform.integration.idm.config.IdmClientServiceConfig;
import com.epam.digital.data.platform.integration.idm.factory.IdmServiceFactory;
import com.epam.digital.data.platform.integration.idm.model.KeycloakClientProperties;
import com.epam.digital.data.platform.integration.idm.service.IdmService;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Configuration class that sets up authentication components for the external task worker.
 * This includes Keycloak client properties, IdM service for system user authentication,
 * and request interceptors for adding authentication headers to external task requests.
 */
@Configuration
@Import(IdmClientServiceConfig.class)
@ConditionalOnProperty(prefix = "storage.application-context", name = "type", havingValue = "external")
public class AuthConfig {

  /**
   * Creates a Keycloak client properties object for the system user.
   * Only created if the required Keycloak URL and realm properties are present.
   *
   * @return KeycloakClientProperties configured with system user settings
   */
  @Bean
  @ConditionalOnProperty(prefix = "keycloak", name = {"url", "system-user.realm"})
  @ConfigurationProperties(prefix = "keycloak.system-user")
  @ConditionalOnMissingBean(KeycloakClientProperties.class)
  public KeycloakClientProperties systemUserKeycloakClientProperties() {
    return new KeycloakClientProperties();
  }

  /**
   * Creates an IdmService for system user authentication.
   * Only created if systemUserKeycloakClientProperties bean is available.
   *
   * @param systemUserKeycloakClientProperties The Keycloak client properties for system user
   * @param idmServiceFactory Factory for creating IdmService instances
   * @return IdmService configured for system user authentication
   */
  @Bean("systemUserKeycloakClientService")
  @ConditionalOnBean(name = "systemUserKeycloakClientProperties")
  @ConditionalOnMissingBean(IdmService.class)
  public IdmService systemUserIdmService(
      @NonNull KeycloakClientProperties systemUserKeycloakClientProperties,
      @NonNull IdmServiceFactory idmServiceFactory) {
    return idmServiceFactory.createIdmService(
        systemUserKeycloakClientProperties.getRealm(),
        systemUserKeycloakClientProperties.getClientId(),
        systemUserKeycloakClientProperties.getClientSecret());
  }

}
