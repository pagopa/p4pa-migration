package it.gov.pagopa.pu.migration.connector.processexecutions.config;

import it.gov.pagopa.pu.migration.config.json.JsonConfig;
import it.gov.pagopa.pu.migration.connector.BaseApiHolderTest;
import it.gov.pagopa.pu.processexecutions.dto.generated.IngestionFlowFileRequestDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessExecutionsApiHolderTest extends BaseApiHolderTest {

  private ProcessExecutionsApisHolder apisHolder;
  private ProcessExecutionsApiClientConfig apiClientConfig;

  @BeforeEach
  void setUp() {
    apiClientConfig = ProcessExecutionsApiClientConfig.builder()
      .baseUrl("http://example.com")
      .maxAttempts(3)
      .printBodyWhenError(true)
      .build();
    apisHolder = new ProcessExecutionsApisHolder(apiClientConfig, restClientBuilder, new JsonConfig().objectMapperJackson3());

    verifyApplicationNameConfiguration(apisHolder.getIngestionFlowFileControllerApi(null));
  }

  @Test
  void testRetryConfiguration() {
    assertRetry(apiClientConfig,
      accessToken -> {
        apisHolder.getIngestionFlowFileControllerApi(accessToken)
          .createIngestionFlowFile(new IngestionFlowFileRequestDTO());
        return voidMock;
      });
  }

  @Test
  void testClientErrorHandling() {
    assertClientErrorTranscodedWithoutRetry(accessToken -> {
        apisHolder.getIngestionFlowFileControllerApi(accessToken)
          .createIngestionFlowFile(new IngestionFlowFileRequestDTO());
        return voidMock;
      }
    );
  }

  @Test
  void whenGetIngestionFlowFileControllerApiThenAuthenticationShouldBeSetInThreadSafeMode() throws InterruptedException {
    assertAuthenticationShouldBeSetInThreadSafeMode(
      accessToken -> {
        apisHolder.getIngestionFlowFileControllerApi(accessToken)
          .createIngestionFlowFile(new IngestionFlowFileRequestDTO());
        return voidMock;
      },
      apisHolder::unload);
  }

  @Test
  void whenGetIngestionFlowFileEntityControllerApiThenAuthenticationShouldBeSetInThreadSafeMode() throws InterruptedException {
    assertAuthenticationShouldBeSetInThreadSafeMode(
      accessToken ->
        apisHolder.getIngestionFlowFileEntityControllerApi(accessToken)
          .crudGetIngestionflowfile("123"),
      apisHolder::unload);
  }

}
