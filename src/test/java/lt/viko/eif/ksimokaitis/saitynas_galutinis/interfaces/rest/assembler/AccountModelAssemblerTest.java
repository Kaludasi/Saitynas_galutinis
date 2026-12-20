package lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.assembler;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Account;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.dto.AccountResponse;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class AccountModelAssemblerTest {

    private final AccountModelAssembler assembler = new AccountModelAssembler();

    @Test
    void toModelMapsAllAccountFields() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 15, 10, 30);
        Account account = account(5L, "LT121000011101001000", new BigDecimal("150.25"), createdAt);

        AccountResponse response = assembler.toModel(account).getContent();

        assertThat(response).isEqualTo(new AccountResponse(
                5L, "LT121000011101001000", "jonas", new BigDecimal("150.25"), "EUR", createdAt));
    }

    @Test
    void toModelAddsSelfLinkToAccount() {
        EntityModel<AccountResponse> model = assembler.toModel(account(5L, "LT121000011101001000", BigDecimal.TEN, null));

        assertThat(model.getRequiredLink(IanaLinkRelations.SELF).getHref()).endsWith("/api/accounts/5");
    }

    @Test
    void toModelAddsNavigationLinks() {
        EntityModel<AccountResponse> model = assembler.toModel(account(5L, "LT121000011101001000", BigDecimal.TEN, null));

        assertThat(model.getRequiredLink("accounts").getHref()).endsWith("/api/accounts");
        assertThat(model.getRequiredLink("payments").getHref()).endsWith("/api/payments");
        assertThat(model.getRequiredLink("currencies").getHref()).endsWith("/api/currency/all");
    }

    @Test
    void toModelAddsCurrencyLinkForAccountIban() {
        EntityModel<AccountResponse> model = assembler.toModel(account(5L, "LT121000011101001000", BigDecimal.TEN, null));

        assertThat(model.getRequiredLink("currency").getHref())
                .endsWith("/api/accounts/currency/LT121000011101001000");
    }

    @Test
    void toModelHasExactlyFiveLinks() {
        EntityModel<AccountResponse> model = assembler.toModel(account(5L, "LT121000011101001000", BigDecimal.TEN, null));

        assertThat(model.getLinks()).hasSize(5);
    }

    @Test
    void toModelKeepsZeroBalance() {
        EntityModel<AccountResponse> model = assembler.toModel(account(5L, "LT121000011101001000", BigDecimal.ZERO, null));

        assertThat(model.getContent().balance()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    private static Account account(Long id, String iban, BigDecimal balance, LocalDateTime createdAt) {
        Account account = new Account(iban, "jonas", balance, "EUR", 1L, createdAt);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
