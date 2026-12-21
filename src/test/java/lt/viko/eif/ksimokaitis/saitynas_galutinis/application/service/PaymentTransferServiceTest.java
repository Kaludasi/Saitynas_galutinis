package lt.viko.eif.ksimokaitis.saitynas_galutinis.application.service;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Account;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Payment;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.PaymentStatus;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.repository.AccountRepository;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.repository.PaymentRepository;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.dto.PaymentTransferRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentTransferServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private ExchangeRateService exchangeRateService;

    @Mock
    private AccountService accountService;

    @InjectMocks
    private PaymentTransferService paymentTransferService;

    @Test
    void transferRejectsSenderAccountOfAnotherUser() {
        PaymentTransferRequest request = request("LT1", "LT2", "10.00", "EUR");
        Account senderAccount = account("LT1", "jonas", new BigDecimal("100.00"), "EUR", 99L);

        when(accountRepository.findByIban("LT1")).thenReturn(Optional.of(senderAccount));
        when(accountService.getUserIdByUsername("jonas")).thenReturn(10L);

        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Sender account does not belong to the authorized user");

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("100.00");
        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(paymentRepository, exchangeRateService);
    }

    @Test
    void transferMovesFundsAndCompletesPaymentForSameCurrency() {
        PaymentTransferRequest request = request("LT1", "LT2", "10.00", "EUR");
        Account senderAccount = account("LT1", "jonas", new BigDecimal("100.00"), "EUR", 10L);
        Account receiverAccount = account("LT2", "jonas", new BigDecimal("5.00"), "EUR", 10L);

        mockAccounts(senderAccount, receiverAccount);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Payment payment = paymentTransferService.transfer(request, principal("jonas"));

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("90.00");
        assertThat(receiverAccount.getBalance()).isEqualByComparingTo("15.00");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);

        verify(accountRepository).flush();
        verifyNoInteractions(exchangeRateService);
    }

    @Test
    void transferRejectsMissingAmount() {
        PaymentTransferRequest request = request("LT1", "LT2", null, "EUR");

        assertInvalidAmount(request);
    }

    @Test
    void transferRejectsZeroAmount() {
        PaymentTransferRequest request = request("LT1", "LT2", "0.00", "EUR");

        assertInvalidAmount(request);
    }

    @Test
    void transferRejectsNegativeAmount() {
        PaymentTransferRequest request = request("LT1", "LT2", "-0.01", "EUR");

        assertInvalidAmount(request);
    }

    @Test
    void transferRejectsMissingSenderAccount() {
        PaymentTransferRequest request = request(null, "LT2", "10.00", "EUR");

        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Both accounts must be selected");

        verifyNoInteractions(accountRepository, accountService, paymentRepository, exchangeRateService);
    }

    @Test
    void transferRejectsMissingReceiverAccount() {
        PaymentTransferRequest request = request("LT1", null, "10.00", "EUR");

        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Both accounts must be selected");

        verifyNoInteractions(accountRepository, accountService, paymentRepository, exchangeRateService);
    }

    @Test
    void transferRejectsSameSenderAndReceiverAccount() {
        PaymentTransferRequest request = request("LT1", "LT1", "10.00", "EUR");

        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Sender and receiver accounts must be different");

        verifyNoInteractions(accountRepository, accountService, paymentRepository, exchangeRateService);
    }

    @Test
    void transferRejectsUnknownSenderAccount() {
        PaymentTransferRequest request = request("LT1", "LT2", "10.00", "EUR");

        when(accountRepository.findByIban("LT1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Sender account not found");

        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(accountService, paymentRepository, exchangeRateService);
    }

    @Test
    void transferRejectsUnknownReceiverAccount() {
        PaymentTransferRequest request = request("LT1", "LT2", "10.00", "EUR");
        Account senderAccount = account("LT1", "jonas", new BigDecimal("100.00"), "EUR", 10L);

        when(accountRepository.findByIban("LT1")).thenReturn(Optional.of(senderAccount));
        when(accountRepository.findByIban("LT2")).thenReturn(Optional.empty());
        when(accountService.getUserIdByUsername("jonas")).thenReturn(10L);

        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Receiver account not found");

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("100.00");
        verify(accountRepository, never()).save(any(Account.class));
        verify(accountRepository, never()).flush();
        verifyNoInteractions(paymentRepository, exchangeRateService);
    }

    @Test
    void transferRejectsAmountOneCentOverBalance() {
        PaymentTransferRequest request = request("LT1", "LT2", "100.01", "EUR");
        Account senderAccount = account("LT1", "jonas", new BigDecimal("100.00"), "EUR", 10L);

        when(accountRepository.findByIban("LT1")).thenReturn(Optional.of(senderAccount));
        when(accountService.getUserIdByUsername("jonas")).thenReturn(10L);

        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Insufficient funds in the sender account");

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("100.00");
        verify(accountRepository, never()).save(any(Account.class));
        verify(accountRepository, never()).flush();
        verifyNoInteractions(paymentRepository, exchangeRateService);
    }

    @Test
    void transferAcceptsEntireSenderBalance() {
        PaymentTransferRequest request = request("LT1", "LT2", "100.00", "EUR");
        Account senderAccount = account("LT1", "jonas", new BigDecimal("100.00"), "EUR", 10L);
        Account receiverAccount = account("LT2", "petras", new BigDecimal("5.00"), "EUR", 20L);

        mockAccounts(senderAccount, receiverAccount);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Payment payment = paymentTransferService.transfer(request, principal("jonas"));

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("0.00");
        assertThat(receiverAccount.getBalance()).isEqualByComparingTo("105.00");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);

        verify(accountRepository).save(senderAccount);
        verify(accountRepository).save(receiverAccount);
        verifyNoInteractions(exchangeRateService);
    }

    @Test
    void transferConvertsAmountForDifferentCurrencies() {
        PaymentTransferRequest request = request("LT1", "LT2", "10.00", "EUR");
        Account senderAccount = account("LT1", "jonas", new BigDecimal("100.00"), "EUR", 10L);
        Account receiverAccount = account("LT2", "petras", new BigDecimal("5.00"), "USD", 20L);

        mockAccounts(senderAccount, receiverAccount);
        when(exchangeRateService.fetchExchangeRate("EUR", "USD")).thenReturn(new BigDecimal("1.20"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Payment payment = paymentTransferService.transfer(request, principal("jonas"));

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("90.00");
        assertThat(receiverAccount.getBalance()).isEqualByComparingTo("17.00");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);

        verify(exchangeRateService).fetchExchangeRate("EUR", "USD");
    }

    @Test
    void transferRoundsHalfCentUpForOneCentAmount() {
        PaymentTransferRequest request = request("LT1", "LT2", "0.01", "EUR");
        Account senderAccount = account("LT1", "jonas", new BigDecimal("10.00"), "EUR", 10L);
        Account receiverAccount = account("LT2", "petras", BigDecimal.ZERO, "USD", 20L);

        mockAccounts(senderAccount, receiverAccount);
        when(exchangeRateService.fetchExchangeRate("EUR", "USD")).thenReturn(new BigDecimal("1.50"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Payment payment = paymentTransferService.transfer(request, principal("jonas"));

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("9.99");
        assertThat(receiverAccount.getBalance()).isEqualByComparingTo("0.02");
        assertThat(receiverAccount.getBalance().scale()).isEqualTo(2);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
    }

    @Test
    void transferFailsWhenExchangeRateIsUnavailable() {
        PaymentTransferRequest request = request("LT1", "LT2", "10.00", "EUR");
        Account senderAccount = account("LT1", "jonas", new BigDecimal("100.00"), "EUR", 10L);
        Account receiverAccount = account("LT2", "petras", new BigDecimal("5.00"), "USD", 20L);

        mockAccounts(senderAccount, receiverAccount);
        when(exchangeRateService.fetchExchangeRate("EUR", "USD"))
                .thenThrow(new IllegalStateException("Exchange rate is unavailable"));

        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Exchange rate is unavailable");

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("100.00");
        assertThat(receiverAccount.getBalance()).isEqualByComparingTo("5.00");

        verify(accountRepository, never()).save(any(Account.class));
        verify(accountRepository, never()).flush();
        verifyNoInteractions(paymentRepository);
    }

    private void assertInvalidAmount(PaymentTransferRequest request) {
        assertThatThrownBy(() -> paymentTransferService.transfer(request, principal("jonas")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");

        verifyNoInteractions(accountRepository, accountService, paymentRepository, exchangeRateService);
    }

    private void mockAccounts(Account senderAccount, Account receiverAccount) {
        when(accountRepository.findByIban(senderAccount.getIban())).thenReturn(Optional.of(senderAccount));
        when(accountRepository.findByIban(receiverAccount.getIban())).thenReturn(Optional.of(receiverAccount));
        when(accountService.getUserIdByUsername("jonas")).thenReturn(10L);
    }

    private static PaymentTransferRequest request(String sender, String receiver, String amount, String currency) {
        PaymentTransferRequest request = new PaymentTransferRequest();
        request.setSenderAccount(sender);
        request.setReceiverAccount(receiver);
        request.setAmount(amount == null ? null : new BigDecimal(amount));
        request.setCurrency(currency);
        request.setDescription("Test transfer");
        return request;
    }

    private static Account account(String iban, String ownerName, BigDecimal balance, String currency, Long appUserId) {
        return new Account(iban, ownerName, balance, currency, appUserId, LocalDateTime.now());
    }

    private static Principal principal(String username) {
        return () -> username;
    }
}