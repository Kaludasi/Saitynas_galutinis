package lt.viko.eif.ksimokaitis.saitynas_galutinis.application.service;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Account;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.CurrencyExchange;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Payment;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.repository.AccountRepository;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.repository.CurrencyExchangeRepository;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.repository.PaymentRepository;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.persistence.AppUserEntity;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.persistence.AppUserJpaRepository;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.dto.CurrencyExchangeRequest;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.interfaces.rest.dto.CurrencyExchangeResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CurrencyExchangeServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CurrencyExchangeRepository currencyExchangeRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private AppUserJpaRepository appUserJpaRepository;

    @Mock
    private ExchangeRateService exchangeRateService;

    @Spy
    @InjectMocks
    private CurrencyExchangeService currencyExchangeService;

    @Test
    void exchangeRejectsSameSourceAndTargetAccount() {

        //Given
        CurrencyExchangeRequest request = new CurrencyExchangeRequest();
        request.setSourceAccountId(1L);
        request.setTargetAccountId(1L);
        request.setAmount(new BigDecimal("10.00"));

        //When /Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Source and target accounts must be different");
    }

    @Test
    void exchangeAppliesBalancesAndCreatesAuditRecords() {
        AppUserEntity user = new AppUserEntity();
        user.setId(9L);
        user.setUsername("jonas");

        Account source = account(1L, "LT1", "jonas", new BigDecimal("100.00"), "EUR", 9L);
        Account target = account(2L, "LT2", "jonas", new BigDecimal("20.00"), "USD", 9L);
        CurrencyExchangeRequest request = new CurrencyExchangeRequest();
        request.setSourceAccountId(1L);
        request.setTargetAccountId(2L);
        request.setAmount(new BigDecimal("10.00"));

        when(appUserJpaRepository.findByUsername("jonas")).thenReturn(Optional.of(user));
        when(accountRepository.findByIdAndAppUserId(1L, 9L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdAndAppUserId(2L, 9L)).thenReturn(Optional.of(target));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(currencyExchangeRepository.save(any(CurrencyExchange.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(exchangeRateService.fetchExchangeRate("EUR", "USD")).thenReturn(new BigDecimal("1.20"));

        CurrencyExchangeResponse response = currencyExchangeService.exchange(request, "jonas");

        assertThat(response.convertedAmount()).isEqualByComparingTo("12.00");
        assertThat(response.sourceBalance()).isEqualByComparingTo("90.00");
        assertThat(response.targetBalance()).isEqualByComparingTo("32.00");
        assertThat(source.getBalance()).isEqualByComparingTo("90.00");
        assertThat(target.getBalance()).isEqualByComparingTo("32.00");

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository, times(2)).save(paymentCaptor.capture());
        assertThat(paymentCaptor.getAllValues()).hasSize(2);
        verify(currencyExchangeRepository).save(any(CurrencyExchange.class));
    }

    @Test
    void exchangeRejectsMissingAmount() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, null);

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");
        verifyNoInteractions(accountRepository, exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsZeroAmount() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, BigDecimal.ZERO);

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");
        verifyNoInteractions(accountRepository, exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsNegativeAmount() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("-0.01"));

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");
        verifyNoInteractions(accountRepository, exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsMissingSourceAccountId() {
        // Given
        CurrencyExchangeRequest request = request(null, 2L, new BigDecimal("10.00"));

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Both accounts must be selected");
        verifyNoInteractions(accountRepository, exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsMissingTargetAccountId() {
        // Given
        CurrencyExchangeRequest request = request(1L, null, new BigDecimal("10.00"));

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Both accounts must be selected");
        verifyNoInteractions(accountRepository, exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsUnknownUser() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("10.00"));
        when(appUserJpaRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "unknown"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User not found: unknown");
        verifyNoInteractions(accountRepository, exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsSourceAccountNotFoundForUser() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("10.00"));
        mockUser();
        when(accountRepository.findByIdAndAppUserId(1L, 9L)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Source account not found");
        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsTargetAccountNotFoundForUser() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("10.00"));
        Account source = account(1L, "LT1", "jonas", new BigDecimal("100.00"), "EUR", 9L);
        mockUser();
        when(accountRepository.findByIdAndAppUserId(1L, 9L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdAndAppUserId(2L, 9L)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Target account not found");
        assertThat(source.getBalance()).isEqualByComparingTo("100.00");
        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsAccountsWithSameCurrency() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("10.00"));
        Account source = account(1L, "LT1", "jonas", new BigDecimal("100.00"), "EUR", 9L);
        Account target = account(2L, "LT2", "jonas", new BigDecimal("20.00"), "EUR", 9L);
        mockAccounts(source, target);

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Choose accounts with different currencies");
        assertThat(source.getBalance()).isEqualByComparingTo("100.00");
        assertThat(target.getBalance()).isEqualByComparingTo("20.00");
        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeRejectsAmountOneCentOverBalance() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("100.01"));
        Account source = account(1L, "LT1", "jonas", new BigDecimal("100.00"), "EUR", 9L);
        Account target = account(2L, "LT2", "jonas", new BigDecimal("20.00"), "USD", 9L);
        mockAccounts(source, target);

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Insufficient funds in the source account");
        assertThat(source.getBalance()).isEqualByComparingTo("100.00");
        assertThat(target.getBalance()).isEqualByComparingTo("20.00");
        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(exchangeRateService, currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeFailsWhenExchangeRateIsUnavailable() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("10.00"));
        Account source = account(1L, "LT1", "jonas", new BigDecimal("100.00"), "EUR", 9L);
        Account target = account(2L, "LT2", "jonas", new BigDecimal("20.00"), "USD", 9L);
        mockAccounts(source, target);
        when(exchangeRateService.fetchExchangeRate("EUR", "USD"))
                .thenThrow(new IllegalStateException("Exchange rate is unavailable"));

        // When / Then
        assertThatThrownBy(() -> currencyExchangeService.exchange(request, "jonas"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Exchange rate is unavailable");
        assertThat(source.getBalance()).isEqualByComparingTo("100.00");
        assertThat(target.getBalance()).isEqualByComparingTo("20.00");
        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(currencyExchangeRepository, paymentRepository);
    }

    @Test
    void exchangeAcceptsEntireSourceBalance() {
        // Given
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("100.00"));
        Account source = account(1L, "LT1", "jonas", new BigDecimal("100.00"), "EUR", 9L);
        Account target = account(2L, "LT2", "jonas", BigDecimal.ZERO, "USD", 9L);
        mockAccounts(source, target);
        when(exchangeRateService.fetchExchangeRate("EUR", "USD")).thenReturn(new BigDecimal("1.20"));

        // When
        CurrencyExchangeResponse response = currencyExchangeService.exchange(request, "jonas");

        // Then
        assertThat(response.convertedAmount()).isEqualByComparingTo("120.00");
        assertThat(source.getBalance()).isEqualByComparingTo("0.00");
        assertThat(target.getBalance()).isEqualByComparingTo("120.00");
        verify(accountRepository).save(source);
        verify(accountRepository).save(target);
    }

    @Test
    void exchangeRoundsHalfCentUpForOneCentAmount() {
        // Given: 0.01 EUR * 1.50 = 0.015 USD, which rounds to 0.02 USD.
        CurrencyExchangeRequest request = request(1L, 2L, new BigDecimal("0.01"));
        Account source = account(1L, "LT1", "jonas", new BigDecimal("10.00"), "EUR", 9L);
        Account target = account(2L, "LT2", "jonas", BigDecimal.ZERO, "USD", 9L);
        mockAccounts(source, target);
        when(exchangeRateService.fetchExchangeRate("EUR", "USD")).thenReturn(new BigDecimal("1.50"));

        // When
        CurrencyExchangeResponse response = currencyExchangeService.exchange(request, "jonas");

        // Then
        assertThat(response.convertedAmount()).isEqualByComparingTo("0.02");
        assertThat(response.convertedAmount().scale()).isEqualTo(2);
        assertThat(source.getBalance()).isEqualByComparingTo("9.99");
        assertThat(target.getBalance()).isEqualByComparingTo("0.02");
    }

    private CurrencyExchangeRequest request(Long sourceId, Long targetId, BigDecimal amount) {
        CurrencyExchangeRequest request = new CurrencyExchangeRequest();
        request.setSourceAccountId(sourceId);
        request.setTargetAccountId(targetId);
        request.setAmount(amount);
        return request;
    }

    private void mockUser() {
        AppUserEntity user = new AppUserEntity();
        user.setId(9L);
        user.setUsername("jonas");
        when(appUserJpaRepository.findByUsername("jonas")).thenReturn(Optional.of(user));
    }

    private void mockAccounts(Account source, Account target) {
        mockUser();
        when(accountRepository.findByIdAndAppUserId(source.getId(), 9L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdAndAppUserId(target.getId(), 9L)).thenReturn(Optional.of(target));
    }

    private static Account account(Long id, String iban, String ownerName, BigDecimal balance, String currency, Long appUserId) {
        Account account = new Account(iban, ownerName, balance, currency, appUserId, LocalDateTime.now());
        try {
            var field = Account.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(account, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
        return account;
    }
}
