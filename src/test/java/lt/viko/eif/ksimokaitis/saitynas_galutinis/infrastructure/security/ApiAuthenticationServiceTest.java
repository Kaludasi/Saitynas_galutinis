package lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiAuthenticationServiceTest {

    @Mock
    private DatabaseUserDetailsService databaseUserDetailsService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ApiTokenService apiTokenService;

    @InjectMocks
    private ApiAuthenticationService apiAuthenticationService;

    private final UserDetails jonas = User.withUsername("jonas")
            .password("hashed-password")
            .roles("USER")
            .build();

    @Test
    void issueTokenReturnsTokenForCorrectCredentials() {
        when(databaseUserDetailsService.loadUserByUsername("jonas")).thenReturn(jonas);
        when(passwordEncoder.matches("secret", "hashed-password")).thenReturn(true);
        when(apiTokenService.generateToken("jonas")).thenReturn("token-value");

        String token = apiAuthenticationService.issueToken("jonas", "secret");

        assertThat(token).isEqualTo("token-value");
    }

    @Test
    void issueTokenRejectsWrongPassword() {
        when(databaseUserDetailsService.loadUserByUsername("jonas")).thenReturn(jonas);
        when(passwordEncoder.matches("wrong", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> apiAuthenticationService.issueToken("jonas", "wrong"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid username or password.");
        verify(apiTokenService, never()).generateToken(anyString());
    }

    @Test
    void issueTokenRejectsEmptyPassword() {
        when(databaseUserDetailsService.loadUserByUsername("jonas")).thenReturn(jonas);
        when(passwordEncoder.matches("", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> apiAuthenticationService.issueToken("jonas", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid username or password.");
        verify(apiTokenService, never()).generateToken(anyString());
    }

    @Test
    void issueTokenPropagatesUnknownUser() {
        when(databaseUserDetailsService.loadUserByUsername("ghost"))
                .thenThrow(new UsernameNotFoundException("User not found: ghost"));

        assertThatThrownBy(() -> apiAuthenticationService.issueToken("ghost", "secret"))
                .isInstanceOf(UsernameNotFoundException.class);
        verify(apiTokenService, never()).generateToken(anyString());
    }
}
