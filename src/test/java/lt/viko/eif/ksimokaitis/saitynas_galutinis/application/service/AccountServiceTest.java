package lt.viko.eif.ksimokaitis.saitynas_galutinis.application.service;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Account;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.repository.AccountRepository;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.persistence.AppUserEntity;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.persistence.AppUserJpaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AppUserJpaRepository appUserJpaRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    void openAccountForUserIdRejectsUnsupportedCurrency() {
        assertThatThrownBy(() -> accountService.openAccountForUserId(1L, "jonas", "JPY"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unsupported currency.");
    }

    @Test
    void openAccountForUserIdCreatesZeroBalanceAccountWithGeneratedIban() {
        when(accountRepository.existsByIban(any())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Account account = accountService.openAccountForUserId(7L, "jonas", "eur");

        assertThat(account.getAppUserId()).isEqualTo(7L);
        assertThat(account.getOwnerName()).isEqualTo("jonas");
        assertThat(account.getCurrency()).isEqualTo("EUR");
        assertThat(account.getBalance()).isEqualByComparingTo(BigDecimal.ZERO.setScale(2));
        assertThat(account.getIban()).startsWith("LT");
        assertThat(account.getIban()).hasSize(20);
        verify(accountRepository).save(any(Account.class));
    }

    @Test
    void openAccountForUserIdRejectsBlankUsername() {
        // When / Then
        assertThatThrownBy(() -> accountService.openAccountForUserId(7L, "   ", "EUR"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Username is required.");
        verifyNoInteractions(accountRepository);
    }

    @Test
    void openAccountForUserIdRejectsMissingUsername() {
        // When / Then
        assertThatThrownBy(() -> accountService.openAccountForUserId(7L, null, "EUR"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Username is required.");
        verifyNoInteractions(accountRepository);
    }

    @Test
    void openAccountForUserIdRejectsMissingCurrency() {
        // When / Then
        assertThatThrownBy(() -> accountService.openAccountForUserId(7L, "jonas", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unsupported currency.");
        verifyNoInteractions(accountRepository);
    }

    @Test
    void openAccountForUserIdRemovesExtraSpaces() {
        // Given
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        Account account = accountService.openAccountForUserId(7L, "  jonas  ", "  usd  ");

        // Then
        assertThat(account.getOwnerName()).isEqualTo("jonas");
        assertThat(account.getCurrency()).isEqualTo("USD");
    }

    @Test
    void openAccountForUserIdRetriesWhenIbanAlreadyExists() {
        // Given
        when(accountRepository.existsByIban(any())).thenReturn(true, false);
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        Account account = accountService.openAccountForUserId(7L, "jonas", "EUR");

        // Then
        verify(accountRepository, times(2)).existsByIban(any());
        verify(accountRepository).save(account);
        assertThat(account.getIban()).matches("LT[0-9]{18}");
    }

    @Test
    void openAccountForUsernameOpensAccountForExistingUser() {
        // Given
        AppUserEntity user = new AppUserEntity();
        user.setId(7L);
        when(appUserJpaRepository.findByUsername("jonas")).thenReturn(Optional.of(user));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        Account account = accountService.openAccountForUsername("jonas", "GBP");

        // Then
        assertThat(account.getAppUserId()).isEqualTo(7L);
        assertThat(account.getOwnerName()).isEqualTo("jonas");
        assertThat(account.getCurrency()).isEqualTo("GBP");
    }

    @Test
    void openAccountForUsernameRejectsUnknownUser() {
        // Given
        when(appUserJpaRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> accountService.openAccountForUsername("unknown", "EUR"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User not found: unknown");
        verifyNoInteractions(accountRepository);
    }

    @Test
    void getAllAccountsReturnsSavedAccounts() {
        // Given
        Account account = new Account("LT1", "jonas", BigDecimal.ZERO, "EUR", 7L, null);
        when(accountRepository.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(List.of(account));

        // When
        List<Account> accounts = accountService.getAllAccounts();

        // Then
        assertThat(accounts).containsExactly(account);
    }

    @Test
    void getAccountsForUsernameReturnsEmptyListWhenUserHasNoAccounts() {
        // Given
        AppUserEntity user = new AppUserEntity();
        user.setId(7L);
        when(appUserJpaRepository.findByUsername("jonas")).thenReturn(Optional.of(user));
        when(accountRepository.findAllByAppUserIdOrderByCreatedAtDescIdDesc(7L)).thenReturn(List.of());

        // When
        List<Account> accounts = accountService.getAccountsForUsername("jonas");

        // Then
        assertThat(accounts).isEmpty();
        verify(accountRepository).findAllByAppUserIdOrderByCreatedAtDescIdDesc(7L);
    }

    @Test
    void getAccountForUsernameByIdReturnsMatchingAccount() {
        // Given
        AppUserEntity user = new AppUserEntity();
        user.setId(7L);
        Account account = new Account("LT1", "jonas", BigDecimal.ZERO, "EUR", 7L, null);
        when(appUserJpaRepository.findByUsername("jonas")).thenReturn(Optional.of(user));
        when(accountRepository.findByIdAndAppUserId(1L, 7L)).thenReturn(Optional.of(account));

        // When
        Account result = accountService.getAccountForUsernameById("jonas", 1L);

        // Then
        assertThat(result).isSameAs(account);
    }

    @Test
    void getAccountForUsernameByIdRejectsAccountNotFoundForUser() {
        // Given
        AppUserEntity user = new AppUserEntity();
        user.setId(7L);
        when(appUserJpaRepository.findByUsername("jonas")).thenReturn(Optional.of(user));
        when(accountRepository.findByIdAndAppUserId(1L, 7L)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> accountService.getAccountForUsernameById("jonas", 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Account not found");
    }

    @Test
    void getCurrencyByAccountNumberReturnsCurrency() {
        // Given
        Account account = new Account("LT1", "jonas", BigDecimal.ZERO, "USD", 7L, null);
        when(accountRepository.findByIban("LT1")).thenReturn(Optional.of(account));

        // When
        String currency = accountService.getCurrencyByAccountNumber("LT1");

        // Then
        assertThat(currency).isEqualTo("USD");
    }

    @Test
    void getCurrencyByAccountNumberRejectsUnknownIban() {
        // Given
        when(accountRepository.findByIban("LT1")).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> accountService.getCurrencyByAccountNumber("LT1"))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void getSupportedCurrenciesReturnsSortedCurrencies() {
        // When
        List<String> currencies = accountService.getSupportedCurrencies();

        // Then
        assertThat(currencies).containsExactly("EUR", "GBP", "PLN", "USD");
    }
}
