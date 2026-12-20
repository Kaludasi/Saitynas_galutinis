package lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.assembler;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Account;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.CurrencyExchange;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.dto.CurrencyExchangeHistoryResponse;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.EntityModel;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class CurrencyExchangeHistoryModelAssemblerTest {

    private final CurrencyExchangeHistoryModelAssembler assembler = new CurrencyExchangeHistoryModelAssembler();

    @Test
    void toModelMapsExchangeAndBothAccounts() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 3, 10, 9, 15);
        CurrencyExchange exchange = exchange(createdAt);

        CurrencyExchangeHistoryResponse response = assembler.toModel(exchange).getContent();

        assertThat(response).isEqualTo(new CurrencyExchangeHistoryResponse(
                20L,
                3L, "LT121000011101001000",
                4L, "LT601010012345678901",
                new BigDecimal("100.00"), "EUR",
                new BigDecimal("108.50"), "USD",
                new BigDecimal("1.0850"),
                createdAt));
    }

    @Test
    void toModelAddsHistoryAndAccountLinks() {
        EntityModel<CurrencyExchangeHistoryResponse> model = assembler.toModel(exchange(null));

        assertThat(model.getRequiredLink("exchange-history").getHref()).endsWith("/api/currency/exchanges");
        assertThat(model.getRequiredLink("source-account").getHref()).endsWith("/api/accounts/3");
        assertThat(model.getRequiredLink("target-account").getHref()).endsWith("/api/accounts/4");
        assertThat(model.getLinks()).hasSize(3);
    }

    private static CurrencyExchange exchange(LocalDateTime createdAt) {
        Account source = account(3L, "LT121000011101001000", "EUR");
        Account target = account(4L, "LT601010012345678901", "USD");
        CurrencyExchange exchange = new CurrencyExchange(
                source, target,
                new BigDecimal("100.00"), "EUR",
                new BigDecimal("108.50"), "USD",
                new BigDecimal("1.0850"));
        ReflectionTestUtils.setField(exchange, "id", 20L);
        ReflectionTestUtils.setField(exchange, "createdAt", createdAt);
        return exchange;
    }

    private static Account account(Long id, String iban, String currency) {
        Account account = new Account(iban, "jonas", BigDecimal.ZERO, currency, 1L, null);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
