package lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.assembler;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Payment;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.PaymentStatus;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.dto.PaymentResponse;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentModelAssemblerTest {

    private static final String SENDER = "LT121000011101001000";
    private static final String RECEIVER = "LT601010012345678901";

    private final PaymentModelAssembler assembler = new PaymentModelAssembler();

    @Test
    void toModelMapsAllPaymentFields() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 2, 1, 12, 0);
        Payment payment = payment(9L, "Nuoma", createdAt);

        PaymentResponse response = assembler.toModel(payment).getContent();

        assertThat(response).isEqualTo(new PaymentResponse(
                9L, SENDER, RECEIVER, new BigDecimal("25.50"), "EUR",
                PaymentStatus.COMPLETED, "Nuoma", createdAt));
    }

    @Test
    void toModelAddsSelfLinkToPayment() {
        EntityModel<PaymentResponse> model = assembler.toModel(payment(9L, "Nuoma", null));

        assertThat(model.getRequiredLink(IanaLinkRelations.SELF).getHref()).endsWith("/api/payments/9");
        assertThat(model.getRequiredLink("payments").getHref()).endsWith("/api/payments");
    }

    @Test
    void toModelAddsCurrencyLinksForSenderAndReceiver() {
        EntityModel<PaymentResponse> model = assembler.toModel(payment(9L, "Nuoma", null));

        assertThat(model.getRequiredLink("sender-currency").getHref())
                .endsWith("/api/accounts/currency/" + SENDER);
        assertThat(model.getRequiredLink("receiver-currency").getHref())
                .endsWith("/api/accounts/currency/" + RECEIVER);
    }

    @Test
    void toModelHandlesPaymentWithoutDescription() {
        EntityModel<PaymentResponse> model = assembler.toModel(payment(9L, null, null));

        assertThat(model.getContent().description()).isNull();
        assertThat(model.getLinks()).hasSize(4);
    }

    private static Payment payment(Long id, String description, LocalDateTime createdAt) {
        Payment payment = new Payment(SENDER, RECEIVER, new BigDecimal("25.50"), "EUR",
                PaymentStatus.COMPLETED, description, createdAt);
        ReflectionTestUtils.setField(payment, "id", id);
        return payment;
    }
}
