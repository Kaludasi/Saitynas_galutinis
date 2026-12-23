package lt.viko.eif.ksimokaitis.saitynas_galutinis.demo;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CI/CD demo: a deliberately wrong expectation.
 * GitHub Actions must turn red on the "Run tests" step.
 * Delete this file to move on to the low-coverage demo.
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
