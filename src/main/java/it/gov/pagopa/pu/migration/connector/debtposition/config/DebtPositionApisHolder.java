package it.gov.pagopa.pu.migration.connector.debtposition.config;

import it.gov.pagopa.pu.debtpositions.client.generated.DebtPositionTypeOrgEntityControllerApi;
import it.gov.pagopa.pu.debtpositions.client.generated.DebtPositionTypeOrgSearchControllerApi;
import it.gov.pagopa.pu.debtpositions.dto.generated.DebtPositionErrorDTO;
import it.gov.pagopa.pu.debtpositions.generated.ApiClient;
import it.gov.pagopa.pu.migration.config.rest.HttpClientErrorJsonBodyHandler;
import it.gov.pagopa.pu.migration.connector.debtposition.mapper.DebtPositionErrorDTOMapper;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@Service
public class DebtPositionApisHolder {
    private final DebtPositionTypeOrgEntityControllerApi debtPositionTypeOrgEntityApi;
    private final DebtPositionTypeOrgSearchControllerApi debtPositionTypeOrgSearchControllerApi;

    /** it will store the actual accessToken */
    private final ThreadLocal<String> authContextHolder = new ThreadLocal<>();

    public DebtPositionApisHolder(
            DebtPositionApiClientConfig clientConfig,
            RestClient.Builder restClientBuilder,
            JsonMapper jsonMapper
    ) {
        RestClient restClient = clientConfig.buildRestClient(restClientBuilder, new HttpClientErrorJsonBodyHandler<>(jsonMapper, "DEBT-POSITIONS",
          DebtPositionErrorDTO.class, DebtPositionErrorDTOMapper::map)
        );
        ApiClient apiClient = new ApiClient(restClient);
        apiClient.setBasePath(clientConfig.getBaseUrl());
        apiClient.setBearerToken(authContextHolder::get);

        this.debtPositionTypeOrgEntityApi = new DebtPositionTypeOrgEntityControllerApi(apiClient);
        this.debtPositionTypeOrgSearchControllerApi = new DebtPositionTypeOrgSearchControllerApi(apiClient);
    }

    @PreDestroy
    public void unload() {
        authContextHolder.remove();
    }

    public DebtPositionTypeOrgEntityControllerApi getDebtPositionTypeOrgEntityApi(String accessToken) {
        return getApi(accessToken,  debtPositionTypeOrgEntityApi);
    }

    public DebtPositionTypeOrgSearchControllerApi getDebtPositionTypeOrgSearchControllerApi(String accessToken) {
        return getApi(accessToken,  debtPositionTypeOrgSearchControllerApi);
    }

    private <T> T getApi(String accessToken, T api) {
        authContextHolder.set(accessToken);
        return api;
    }
}
