package lt.viko.eif.ksimokaitis.saitynas_galutinis.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExchangeRateServiceTest {

    private static final String API_URL =
            "https://api.currencyapi.com/v3/latest?apikey=test-key&base_currency=EUR&currencies=USD";

    @Mock
    private RestTemplate restTemplate;

    private ExchangeRateService exchangeRateService;

    @BeforeEach
    void setUp() {
        exchangeRateService = new ExchangeRateService();


        ReflectionTestUtils.setField(exchangeRateService, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(exchangeRateService, "currencyApiKey", "test-key");
    }

    @Test
    void fetchExchangeRateReturnsRequestedCurrencyRate() {
        // Given
        CurrencyExchangeService.CurrencyApiResponse response = new CurrencyExchangeService.CurrencyApiResponse(
                Map.of("USD", new CurrencyExchangeService.CurrencyRate("USD", new BigDecimal("1.20")),
                        "GBP", new CurrencyExchangeService.CurrencyRate("GBP", new BigDecimal("0.85")))
        );
        when(restTemplate.getForObject(API_URL, CurrencyExchangeService.CurrencyApiResponse.class))
                .thenReturn(response);

        // When
        BigDecimal rate = exchangeRateService.fetchExchangeRate("EUR", "USD");

        // Then
        assertThat(rate).isEqualByComparingTo("1.20");
        verify(restTemplate).getForObject(API_URL, CurrencyExchangeService.CurrencyApiResponse.class);
    }

    @Test
    void fetchExchangeRatePreservesSmallDecimalRate() {
        // Given
        CurrencyExchangeService.CurrencyApiResponse response = new CurrencyExchangeService.CurrencyApiResponse(
                Map.of("USD", new CurrencyExchangeService.CurrencyRate("USD", new BigDecimal("0.00012345")))
        );
        when(restTemplate.getForObject(API_URL, CurrencyExchangeService.CurrencyApiResponse.class))
                .thenReturn(response);

        // When
        BigDecimal rate = exchangeRateService.fetchExchangeRate("EUR", "USD");

        // Then
        assertThat(rate).isEqualByComparingTo("0.00012345");
    }

    @Test
    void fetchExchangeRateRejectsMissingApiResponse() {
        // Given
        when(restTemplate.getForObject(API_URL, CurrencyExchangeService.CurrencyApiResponse.class))
                .thenReturn(null);

        // When / Then
        assertThatThrownBy(() -> exchangeRateService.fetchExchangeRate("EUR", "USD"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Exchange rate is unavailable");
    }

    @Test
    void fetchExchangeRateRejectsMissingRateData() {
        // Given
        CurrencyExchangeService.CurrencyApiResponse response = new CurrencyExchangeService.CurrencyApiResponse(null);
        when(restTemplate.getForObject(API_URL, CurrencyExchangeService.CurrencyApiResponse.class))
                .thenReturn(response);

        // When / Then
        assertThatThrownBy(() -> exchangeRateService.fetchExchangeRate("EUR", "USD"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Exchange rate is unavailable");
    }

    @Test
    void fetchExchangeRateRejectsEmptyRateData() {
        // Given
        CurrencyExchangeService.CurrencyApiResponse response = new CurrencyExchangeService.CurrencyApiResponse(Map.of());
        when(restTemplate.getForObject(API_URL, CurrencyExchangeService.CurrencyApiResponse.class))
                .thenReturn(response);

        // When / Then
        assertThatThrownBy(() -> exchangeRateService.fetchExchangeRate("EUR", "USD"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Exchange rate is unavailable");
    }

    @Test
    void fetchExchangeRateRejectsMissingTargetCurrency() {
        // Given
        CurrencyExchangeService.CurrencyApiResponse response = new CurrencyExchangeService.CurrencyApiResponse(
                Map.of("GBP", new CurrencyExchangeService.CurrencyRate("GBP", new BigDecimal("0.85")))
        );
        when(restTemplate.getForObject(API_URL, CurrencyExchangeService.CurrencyApiResponse.class))
                .thenReturn(response);

        // When / Then
        assertThatThrownBy(() -> exchangeRateService.fetchExchangeRate("EUR", "USD"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Exchange rate is unavailable");
    }

    @Test
    void fetchExchangeRateFailsWhenApiRequestFails() {
        // Given
        when(restTemplate.getForObject(API_URL, CurrencyExchangeService.CurrencyApiResponse.class))
                .thenThrow(new RestClientException("API is unavailable"));

        // When / Then
        assertThatThrownBy(() -> exchangeRateService.fetchExchangeRate("EUR", "USD"))
                .isInstanceOf(RestClientException.class)
                .hasMessage("API is unavailable");
    }
}
