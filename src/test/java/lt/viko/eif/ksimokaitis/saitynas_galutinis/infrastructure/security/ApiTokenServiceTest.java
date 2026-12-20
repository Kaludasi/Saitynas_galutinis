package lt.viko.eif.ksimokaitis.saitynas_galutinis.infrastructure.security;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiTokenServiceTest {

    private static final String SECRET = "unit-test-secret";

    private final ApiTokenService apiTokenService = new ApiTokenService(SECRET, 3600);

    @Test
    void generatedTokenIsValidAndReturnsSameUsername() {
        String token = apiTokenService.generateToken("jonas");

        assertThat(apiTokenService.validateAndExtractUsername(token)).isEqualTo("jonas");
    }

    @Test
    void generatedTokenPreservesUsernameWithSpecialCharacters() {
        String username = "jonas.petraitis+test@ąčę";
        String token = apiTokenService.generateToken(username);

        assertThat(apiTokenService.validateAndExtractUsername(token)).isEqualTo(username);
    }

    @Test
    void generatedTokenHasPayloadAndSignatureParts() {
        String token = apiTokenService.generateToken("jonas");

        assertThat(token.split("\\.")).hasSize(2);
    }

    @Test
    void tokenWithZeroValidityIsStillValidInSameSecond() {
        ApiTokenService zeroValidityService = new ApiTokenService(SECRET, 0);
        String token = zeroValidityService.generateToken("jonas");

        assertThat(zeroValidityService.validateAndExtractUsername(token)).isEqualTo("jonas");
    }

    @Test
    void validateRejectsExpiredToken() {
        ApiTokenService expiredTokenService = new ApiTokenService(SECRET, -1);
        String token = expiredTokenService.generateToken("jonas");

        assertThatThrownBy(() -> expiredTokenService.validateAndExtractUsername(token))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("API token has expired.");
    }

    @Test
    void validateRejectsTokenSignedWithDifferentSecret() {
        String foreignToken = new ApiTokenService("other-secret", 3600).generateToken("jonas");

        assertThatThrownBy(() -> apiTokenService.validateAndExtractUsername(foreignToken))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid API token signature.");
    }

    @Test
    void validateRejectsTokenWithTamperedPayload() {
        String token = apiTokenService.generateToken("jonas");
        String signature = token.split("\\.")[1];
        long expiresAt = Instant.now().plusSeconds(3600).getEpochSecond();
        String forgedPayload = encode(encode("admin") + ":" + expiresAt);

        assertThatThrownBy(() -> apiTokenService.validateAndExtractUsername(forgedPayload + "." + signature))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid API token signature.");
    }

    @Test
    void validateRejectsTokenWithoutSignaturePart() {
        assertThatThrownBy(() -> apiTokenService.validateAndExtractUsername("onlyPayload"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid API token format.");
    }

    @Test
    void validateRejectsTokenWithTooManyParts() {
        assertThatThrownBy(() -> apiTokenService.validateAndExtractUsername("a.b.c"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid API token format.");
    }

    @Test
    void validateRejectsEmptyToken() {
        assertThatThrownBy(() -> apiTokenService.validateAndExtractUsername(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid API token format.");
    }

    @Test
    void validateRejectsCorrectlySignedPayloadWithoutExpiry() {
        String payload = encode("jonas");
        String token = encode(payload) + "." + sign(payload);

        assertThatThrownBy(() -> apiTokenService.validateAndExtractUsername(token))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid API token payload.");
    }

    @Test
    void validateRejectsTokenThatIsNotBase64() {
        assertThatThrownBy(() -> apiTokenService.validateAndExtractUsername("not*base64.signature"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String sign(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
