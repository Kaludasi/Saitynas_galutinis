package lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.assembler;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.dto.CurrencyExchangeResponse;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.EntityModel;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CurrencyExchangeModelAssemblerTest {

    private final CurrencyExchangeModelAssembler assembler = new CurrencyExchangeModelAssembler();

    private final CurrencyExchangeResponse response = new CurrencyExchangeResponse(
            3L, "LT121000011101001000",
            4L, "LT601010012345678901",
            new BigDecimal("100.00"), "EUR", "USD",
            new BigDecimal("1.0850"), new BigDecimal("108.50"),
            new BigDecimal("400.00"), new BigDecimal("208.50"));

    @Test
    void toModelKeepsResponseUnchanged() {
        EntityModel<CurrencyExchangeResponse> model = assembler.toModel(response);

        assertThat(model.getContent()).isSameAs(response);
    }

    @Test
    void toModelAddsLinksToSourceAndTargetAccounts() {
        EntityModel<CurrencyExchangeResponse> model = assembler.toModel(response);

        assertThat(model.getRequiredLink("source-account").getHref()).endsWith("/api/accounts/3");
        assertThat(model.getRequiredLink("target-account").getHref()).endsWith("/api/accounts/4");
    }

    @Test
    void toModelAddsCurrenciesAndPaymentsLinks() {
        EntityModel<CurrencyExchangeResponse> model = assembler.toModel(response);

        assertThat(model.getRequiredLink("currencies").getHref()).endsWith("/api/currency/all");
        assertThat(model.getRequiredLink("payments").getHref()).endsWith("/api/payments");
        assertThat(model.getLinks()).hasSize(4);
    }
}
