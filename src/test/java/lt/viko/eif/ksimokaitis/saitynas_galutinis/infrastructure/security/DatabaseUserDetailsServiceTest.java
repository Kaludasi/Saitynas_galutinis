package lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.security;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.persistence.AppUserEntity;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.persistence.AppUserJpaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DatabaseUserDetailsServiceTest {

    @Mock
    private AppUserJpaRepository appUserJpaRepository;

    @InjectMocks
    private DatabaseUserDetailsService databaseUserDetailsService;

    @Test
    void loadUserByUsernameMapsEnabledUser() {
        when(appUserJpaRepository.findByUsername("jonas")).thenReturn(Optional.of(user(true)));

        UserDetails details = databaseUserDetailsService.loadUserByUsername("jonas");

        assertThat(details.getUsername()).isEqualTo("jonas");
        assertThat(details.getPassword()).isEqualTo("hashed-password");
        assertThat(details.isEnabled()).isTrue();
        assertThat(details.getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_USER");
    }

    @Test
    void loadUserByUsernameMarksDisabledUserAsDisabled() {
        when(appUserJpaRepository.findByUsername("jonas")).thenReturn(Optional.of(user(false)));

        UserDetails details = databaseUserDetailsService.loadUserByUsername("jonas");

        assertThat(details.isEnabled()).isFalse();
    }

    @Test
    void loadUserByUsernameRejectsUnknownUser() {
        when(appUserJpaRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> databaseUserDetailsService.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("User not found: ghost");
    }

    private static AppUserEntity user(boolean enabled) {
        AppUserEntity entity = new AppUserEntity();
        entity.setUsername("jonas");
        entity.setEmail("jonas@example.com");
        entity.setPasswordHash("hashed-password");
        entity.setRole("USER");
        entity.setEnabled(enabled);
        return entity;
    }
}
