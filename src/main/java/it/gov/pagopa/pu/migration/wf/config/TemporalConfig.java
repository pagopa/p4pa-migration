package it.gov.pagopa.pu.migration.wf.config;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.opentracingshim.OpenTracingShim;
import io.opentracing.Tracer;
import io.temporal.common.converter.DataConverter;
import io.temporal.common.converter.DefaultDataConverter;
import io.temporal.common.converter.Jackson3JsonPayloadConverter;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@ConfigurationProperties(prefix = "temporal")
@Data
public class TemporalConfig {

  @NestedConfigurationProperty
  private TemporalTimeoutsConfig timeouts;

  @Bean
  public Tracer globalTracer(OpenTelemetry openTelemetry){
    /* Temporal still rely on OpenTracing, there is a community module which could be used to replace it: https://temporal.io/code-exchange/native-opentelemetry-usage
     * Actually it would be better to still use OpenTracing, waiting for an official support for OpenTelemetry
     * Once removed this, probably we could remove also:
     * * io.opentelemetry.opentracingshim.SpanShimHolder
     * * OpenTracingShimObservationHandler
     * * OpenTracingShimSlf4jEventListenerSupport
     */
    return OpenTracingShim.createTracerShim(openTelemetry);
  }

  @Bean
  public DataConverter temporalDataConverter(JsonMapper jsonMapper){
    return DefaultDataConverter.newDefaultInstance()
      .withPayloadConverterOverrides(new Jackson3JsonPayloadConverter(jsonMapper));
  }

  @Getter
  @Setter
  public static class TemporalTimeoutsConfig {
    private long systemInfo;
    private long rpcLongPoll;
    private long rpcQuery;
    private long rpcGeneric;
  }
}
