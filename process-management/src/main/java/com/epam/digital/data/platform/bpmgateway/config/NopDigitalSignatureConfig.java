package com.epam.digital.data.platform.bpmgateway.config;

import com.epam.digital.data.platform.bpmgateway.remote.DigitalSignatureRemoteService;
import com.epam.digital.data.platform.bpmgateway.remote.impl.NopDigitalSignatureRemoteServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@ConditionalOnProperty(value = "digital-signature.provider", havingValue = "nop")
public class NopDigitalSignatureConfig {

  @Bean
  public DigitalSignatureRemoteService digitalSignatureRemoteService() {
    return new NopDigitalSignatureRemoteServiceImpl();
  }
}
