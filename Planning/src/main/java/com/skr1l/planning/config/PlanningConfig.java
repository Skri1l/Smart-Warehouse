package com.skr1l.planning.config;

import com.skr1l.planning.forecast.ForecastStrategy;
import com.skr1l.planning.forecast.WeekdayAverageForecastStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Clock;

@Configuration
public class PlanningConfig {

  @Bean
  public Clock clock() {
    return Clock.systemDefaultZone();
  }

  @Bean
  public ForecastStrategy forecastStrategy() {
    return new WeekdayAverageForecastStrategy();
  }

  @Bean
  public RestClient backendRestClient(BackendProperties properties) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(properties.connectTimeout());
    factory.setReadTimeout(properties.readTimeout());

    return RestClient.builder()
      .baseUrl(properties.baseUrl())
      .requestFactory(factory)
      .build();
  }
}
