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

package com.epam.digital.data.platform.bpmgateway.mock.server;

import com.epam.digital.data.platform.bpmgateway.util.WireMockUtil;
import com.epam.digital.data.platform.integration.idm.service.IdmService;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.net.MalformedURLException;
import okhttp3.OkHttpClient;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WireMockConfig {

  @Qualifier("bpms")
  @Bean(destroyMethod = "stop")
  public WireMockServer bpmsWireMock(@Value("${bpms.url}") String urlStr)
      throws MalformedURLException {
    return WireMockUtil.createAndStartMockServerForUrl(urlStr);
  }

  @Qualifier("dso")
  @Bean(destroyMethod = "stop")
  public WireMockServer restDsoClientWireMock(@Value("${dso.url}") String urlStr)
      throws MalformedURLException {
    return WireMockUtil.createAndStartMockServerForUrl(urlStr);
  }

  @Qualifier("ceph")
  @Bean(destroyMethod = "stop")
  public WireMockServer cephWireMock(@Value("${storage.backend.ceph.http-endpoint}") String urlStr)
      throws MalformedURLException {
    return WireMockUtil.createAndStartMockServerForUrl(urlStr);
  }

  @Qualifier("form-provider")
  @Bean(destroyMethod = "stop")
  public WireMockServer formProviderWireMock(
      @Value("${form-submission-validation.url}") String urlStr)
      throws MalformedURLException {
    return WireMockUtil.createAndStartMockServerForUrl(urlStr);
  }

  @Qualifier("digital-signature")
  @Bean(destroyMethod = "stop")
  public WireMockServer digitalSignatureWireMock(
      @Value("${digital-signature-service.url}") String urlStr)
      throws MalformedURLException {
    return WireMockUtil.createAndStartMockServerForUrl(urlStr);
  }

  @Bean(destroyMethod = "stop")
  @Qualifier("externalContextMockServer")
  WireMockServer externalContextMockServer(@Value("${storage.externalContext.service.base-url}") String baseUrl) throws MalformedURLException {
    return WireMockUtil.createAndStartMockServerForUrl(baseUrl);
  }

  @Bean
  public IdmService idmService() {
    return Mockito.mock(IdmService.class);
  }

  @Bean
  public OkHttpClient okHttpClient() {
    return new OkHttpClient();
  }
}
