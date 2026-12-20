package lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiBearerAuthenticationFilterTest {

    @Mock
    private ApiTokenService apiTokenService;

    @Mock
    private DatabaseUserDetailsService databaseUserDetailsService;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private ApiBearerAuthenticationFilter filter;

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void requestWithoutAuthorizationHeaderPassesThroughUnauthenticated() throws Exception {
        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(apiTokenService, databaseUserDetailsService);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void requestWithNonBearerSchemePassesThroughUnauthenticated() throws Exception {
        request.addHeader("Authorization", "Basic am9uYXM6c2VjcmV0");

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(apiTokenService, databaseUserDetailsService);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void bearerWithoutSpaceIsNotTreatedAsToken() throws Exception {
        request.addHeader("Authorization", "Bearertoken-value");

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(apiTokenService);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void validBearerTokenAuthenticatesUser() throws Exception {
        UserDetails jonas = User.withUsername("jonas").password("hash").roles("USER").build();
        request.addHeader("Authorization", "Bearer token-value");
        when(apiTokenService.validateAndExtractUsername("token-value")).thenReturn("jonas");
        when(databaseUserDetailsService.loadUserByUsername("jonas")).thenReturn(jonas);

        filter.doFilter(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("jonas");
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_USER");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void existingAuthenticationIsNotReplaced() throws Exception {
        Authentication existing = new UsernamePasswordAuthenticationToken("petras", null, java.util.List.of());
        SecurityContextHolder.getContext().setAuthentication(existing);
        request.addHeader("Authorization", "Bearer token-value");
        when(apiTokenService.validateAndExtractUsername("token-value")).thenReturn("jonas");

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(existing);
        verify(databaseUserDetailsService, never()).loadUserByUsername(anyString());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void invalidBearerTokenStopsRequestWithException() throws Exception {
        request.addHeader("Authorization", "Bearer broken");
        when(apiTokenService.validateAndExtractUsername("broken"))
                .thenThrow(new IllegalArgumentException("Invalid API token format."));

        assertThatThrownBy(() -> filter.doFilter(request, response, filterChain))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid API token format.");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain, never()).doFilter(request, response);
    }
}
