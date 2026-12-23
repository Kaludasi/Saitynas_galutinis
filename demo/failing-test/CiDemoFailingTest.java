package lt.viko.eif.ksimokaitis.saitynas_galutinis.demo;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CI/CD demo: a deliberately wrong expectation.
 * Copy to src/test/java/lt/viko/eif/ksimokaitis/saitynas_galutinis/demo/ and push.
 * GitHub Actions must turn red on the "Run tests" step.
 */
class CiDemoFailingTest {

    @Test
    void exchangeAmountIsRoundedToTwoDecimals() {
        BigDecimal converted = new BigDecimal("100.00")
                .multiply(new BigDecimal("1.0855"))
                .setScale(2, RoundingMode.HALF_UP);

        // Correct value is 108.55 - the test expects 108.50 on purpose.
        assertThat(converted).isEqualByComparingTo("108.50");
    }
}
