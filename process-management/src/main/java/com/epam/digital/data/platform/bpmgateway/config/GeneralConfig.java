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

import com.epam.digital.data.platform.settings.client.BpSettingsClient;
import com.epam.digital.data.platform.bpmgateway.client.DigitalSignatureServiceClient;
import com.epam.digital.data.platform.bpms.client.config.FeignConfig;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.http.converter.autoconfigure.ClientHttpMessageConvertersCustomizer;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.support.FeignHttpMessageConverters;
import org.springframework.cloud.openfeign.support.HttpMessageConverterCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ext.javatime.deser.LocalDateDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.module.SimpleModule;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;


/**
 * The class represents a holder for beans of the general configuration. Each method produces a bean
 * and must be annotated with @Bean annotation to be managed by the Spring container. The method
 * should create, set up and return an instance of a bean.
 */
@Configuration
@EnableAspectJAutoProxy
@EnableFeignClients(clients = {
    DigitalSignatureServiceClient.class,
    BpSettingsClient.class
})
@Import(FeignConfig.class)
public class GeneralConfig {

  private static final String DATE_FORMAT = "yyyy-MM-dd";
  private static final String DATE_TIME_FORMAT = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";
  private static final String DATE_TIME_DESERIALIZE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss[.SSS]['Z']";

  @Bean
  @ConditionalOnMissingBean
  public FeignHttpMessageConverters feignHttpMessageConverters(
      ObjectProvider<ClientHttpMessageConvertersCustomizer> customizers,
      ObjectProvider<HttpMessageConverterCustomizer> cloudCustomizers) {
    return new FeignHttpMessageConverters(customizers, cloudCustomizers);
  }

  @Bean
  public JsonMapperBuilderCustomizer jacksonObjectMapperBuilderCustomizer() {
    return builder -> {
      builder.defaultDateFormat(new SimpleDateFormat(DATE_TIME_FORMAT));

      builder.configure(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, false);

      SimpleModule localDateModule = new SimpleModule();
      localDateModule.addSerializer(LocalDate.class, new LocalDateSerializer(DateTimeFormatter.ofPattern(DATE_FORMAT)));
      builder.addModule(localDateModule);

      SimpleModule localDateTimeModule = new SimpleModule();
      localDateTimeModule.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(DateTimeFormatter.ofPattern(DATE_TIME_FORMAT)));
      builder.addModule(localDateTimeModule);

      SimpleModule localDateDeserializeModule = new SimpleModule();
      localDateDeserializeModule.addDeserializer(LocalDate.class, new LocalDateDeserializer(DateTimeFormatter.ofPattern(DATE_FORMAT)));
      builder.addModule(localDateDeserializeModule);

      SimpleModule localDateTimeDeserializeModule = new SimpleModule();
      localDateTimeDeserializeModule.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(DateTimeFormatter.ofPattern(DATE_TIME_DESERIALIZE_FORMAT)));
      builder.addModule(localDateTimeDeserializeModule);
    };
  }

  @Bean
  public TaskScheduler taskScheduler() {
    ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
    scheduler.setPoolSize(10);
    scheduler.setThreadNamePrefix("task-scheduler-");
    scheduler.initialize();
    return scheduler;
  }
}
