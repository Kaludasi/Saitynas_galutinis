package lt.viko.eif.ksimokaitis.saitynas_galutinis.application.service;

import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.Payment;
import lt.viko.eif.ksimokaitis.saitynas_galutinis.domain.model.PaymentStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CI/CD demo: new feature pushed WITHOUT unit tests.
 * Copy to src/main/java/lt/viko/eif/ksimokaitis/saitynas_galutinis/application/service/ and push.
 * Line coverage drops below the 80% minimum and GitHub Actions must turn red
 * on jacocoTestCoverageVerification.
 */
@Service
public class AccountStatementService {

    private static final String CSV_HEADER = "date;sender;receiver;amount;currency;status;description";

    public String exportCsv(String iban, List<Payment> payments) {
        if (iban == null || iban.isBlank()) {
            throw new IllegalArgumentException("IBAN is required.");
        }
        StringBuilder csv = new StringBuilder(CSV_HEADER);
        for (Payment payment : payments) {
            if (!belongsTo(iban, payment)) {
                continue;
            }
            csv.append('\n');
            csv.append(formatDate(payment.getCreatedAt())).append(';');
            csv.append(payment.getSenderAccount()).append(';');
            csv.append(payment.getReceiverAccount()).append(';');
            csv.append(signedAmount(iban, payment).toPlainString()).append(';');
            csv.append(payment.getCurrency()).append(';');
            csv.append(payment.getStatus()).append(';');
            csv.append(escape(payment.getDescription()));
        }
        return csv.toString();
    }

    public BigDecimal totalIncoming(String iban, List<Payment> payments) {
        BigDecimal total = BigDecimal.ZERO;
        for (Payment payment : payments) {
            if (isCompleted(payment) && iban.equals(payment.getReceiverAccount())) {
                total = total.add(payment.getAmount());
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal totalOutgoing(String iban, List<Payment> payments) {
        BigDecimal total = BigDecimal.ZERO;
        for (Payment payment : payments) {
            if (isCompleted(payment) && iban.equals(payment.getSenderAccount())) {
                total = total.add(payment.getAmount());
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal netChange(String iban, List<Payment> payments) {
        BigDecimal incoming = totalIncoming(iban, payments);
        BigDecimal outgoing = totalOutgoing(iban, payments);
        return incoming.subtract(outgoing);
    }

    public List<Payment> filterByPeriod(List<Payment> payments, LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Period start and end are required.");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("Period start must be before period end.");
        }
        List<Payment> result = new ArrayList<>();
        for (Payment payment : payments) {
            LocalDate date = payment.getCreatedAt().toLocalDate();
            if (!date.isBefore(from) && !date.isAfter(to)) {
                result.add(payment);
            }
        }
        return result;
    }

    public Map<String, BigDecimal> totalsByCounterparty(String iban, List<Payment> payments) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (Payment payment : payments) {
            if (!isCompleted(payment) || !belongsTo(iban, payment)) {
                continue;
            }
            String counterparty = iban.equals(payment.getSenderAccount())
                    ? payment.getReceiverAccount()
                    : payment.getSenderAccount();
            BigDecimal current = totals.getOrDefault(counterparty, BigDecimal.ZERO);
            totals.put(counterparty, current.add(signedAmount(iban, payment)));
        }
        return totals;
    }

    public Payment largestPayment(String iban, List<Payment> payments) {
        Payment largest = null;
        for (Payment payment : payments) {
            if (!belongsTo(iban, payment)) {
                continue;
            }
            if (largest == null || payment.getAmount().compareTo(largest.getAmount()) > 0) {
                largest = payment;
            }
        }
        if (largest == null) {
            throw new IllegalStateException("Account has no payments.");
        }
        return largest;
    }

    public long countByStatus(String iban, List<Payment> payments, PaymentStatus status) {
        long count = 0;
        for (Payment payment : payments) {
            if (belongsTo(iban, payment) && payment.getStatus() == status) {
                count++;
            }
        }
        return count;
    }

    public String summaryLine(String iban, List<Payment> payments) {
        BigDecimal incoming = totalIncoming(iban, payments);
        BigDecimal outgoing = totalOutgoing(iban, payments);
        BigDecimal net = incoming.subtract(outgoing);
        long completed = countByStatus(iban, payments, PaymentStatus.COMPLETED);
        return "Account " + iban
                + ": incoming " + incoming.toPlainString()
                + ", outgoing " + outgoing.toPlainString()
                + ", net " + net.toPlainString()
                + ", completed payments " + completed;
    }

    public BigDecimal averageOutgoingPayment(String iban, List<Payment> payments) {
        BigDecimal total = BigDecimal.ZERO;
        int count = 0;
        for (Payment payment : payments) {
            if (isCompleted(payment) && iban.equals(payment.getSenderAccount())) {
                total = total.add(payment.getAmount());
                count++;
            }
        }
        if (count == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return total.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    public Map<String, BigDecimal> monthlyNetChange(String iban, List<Payment> payments) {
        Map<String, BigDecimal> months = new LinkedHashMap<>();
        for (Payment payment : payments) {
            if (!isCompleted(payment) || !belongsTo(iban, payment)) {
                continue;
            }
            LocalDate date = payment.getCreatedAt().toLocalDate();
            String month = date.getYear() + "-" + String.format("%02d", date.getMonthValue());
            BigDecimal current = months.getOrDefault(month, BigDecimal.ZERO);
            months.put(month, current.add(signedAmount(iban, payment)));
        }
        return months;
    }

    public List<Payment> pendingPayments(String iban, List<Payment> payments) {
        List<Payment> pending = new ArrayList<>();
        for (Payment payment : payments) {
            if (belongsTo(iban, payment) && payment.getStatus() == PaymentStatus.PENDING) {
                pending.add(payment);
            }
        }
        return pending;
    }

    public void validateStatementRequest(String iban, LocalDate from, LocalDate to) {
        if (iban == null || iban.isBlank()) {
            throw new IllegalArgumentException("IBAN is required.");
        }
        if (!iban.startsWith("LT") || iban.length() != 20) {
            throw new IllegalArgumentException("Only Lithuanian IBANs are supported.");
        }
        if (from == null || to == null) {
            throw new IllegalArgumentException("Period start and end are required.");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("Period start must be before period end.");
        }
        if (from.plusYears(1).isBefore(to)) {
            throw new IllegalArgumentException("Statement period cannot be longer than one year.");
        }
    }

    private boolean belongsTo(String iban, Payment payment) {
        return iban.equals(payment.getSenderAccount()) || iban.equals(payment.getReceiverAccount());
    }

    private boolean isCompleted(Payment payment) {
        return payment.getStatus() == PaymentStatus.COMPLETED;
    }

    private BigDecimal signedAmount(String iban, Payment payment) {
        if (iban.equals(payment.getSenderAccount())) {
            return payment.getAmount().negate();
        }
        return payment.getAmount();
    }

    private String formatDate(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        return dateTime.toLocalDate().toString();
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(";") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
