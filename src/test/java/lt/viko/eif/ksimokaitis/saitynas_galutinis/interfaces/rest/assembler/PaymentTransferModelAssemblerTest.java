package lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.assembler;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.dto.PaymentTransferResponse;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.EntityModel;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentTransferModelAssemblerTest {

    private final PaymentTransferModelAssembler assembler = new PaymentTransferModelAssembler();

    @Test
    void toModelAddsPaymentLinkWhenPaymentWasCreated() {
        EntityModel<PaymentTransferResponse> model =
                assembler.toModel(new PaymentTransferResponse("Transfer completed.", 12L));

        assertThat(model.getContent().message()).isEqualTo("Transfer completed.");
        assertThat(model.getRequiredLink("payments").getHref()).endsWith("/api/payments");
        assertThat(model.getRequiredLink("payment").getHref()).endsWith("/api/payments/12");
        assertThat(model.getLinks()).hasSize(2);
    }

    @Test
    void toModelSkipsPaymentLinkWhenPaymentIdIsMissing() {
        EntityModel<PaymentTransferResponse> model =
                assembler.toModel(new PaymentTransferResponse("Transfer failed.", null));

        assertThat(model.getLink("payment")).isEmpty();
        assertThat(model.getRequiredLink("payments").getHref()).endsWith("/api/payments");
        assertThat(model.getLinks()).hasSize(1);
    }
}
