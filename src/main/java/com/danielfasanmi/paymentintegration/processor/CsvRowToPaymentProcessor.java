package com.danielfasanmi.paymentintegration.processor;

import com.danielfasanmi.paymentintegration.model.PaymentRecord;
import org.apache.camel.Exchange;
import org.apache.camel.Processor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * Converts a parsed CSV row (List of Strings, courtesy of camel-csv) into a
 * PaymentRecord, applying field-level validation. Invalid records are not
 * thrown away here; they are tagged with a validationError so the route's
 * content-based router can decide where to send them.
 */
@Component("csvRowToPaymentProcessor")
public class CsvRowToPaymentProcessor implements Processor {

    private static final Set<String> SUPPORTED_CURRENCIES = Set.of("NGN", "USD", "EUR", "GBP");
    private static final int EXPECTED_COLUMNS = 5;

    @Override
    @SuppressWarnings("unchecked")
    public void process(Exchange exchange) throws Exception {
        List<String> row = exchange.getIn().getBody(List.class);
        String sourceFile = exchange.getIn().getHeader(Exchange.FILE_NAME, String.class);

        PaymentRecord record = buildRecord(row, sourceFile);
        exchange.getIn().setBody(record);
    }

    private PaymentRecord buildRecord(List<String> row, String sourceFile) {
        PaymentRecord.PaymentRecordBuilder builder = PaymentRecord.builder().sourceFile(sourceFile);

        if (row == null || row.size() != EXPECTED_COLUMNS) {
            return builder
                    .validationError("Expected " + EXPECTED_COLUMNS + " columns but got "
                            + (row == null ? 0 : row.size()))
                    .build();
        }

        String reference = trim(row.get(0));
        String beneficiaryName = trim(row.get(1));
        String beneficiaryAccount = trim(row.get(2));
        String rawAmount = trim(row.get(3));
        String currency = trim(row.get(4)).toUpperCase();

        builder.reference(reference)
                .beneficiaryName(beneficiaryName)
                .beneficiaryAccount(beneficiaryAccount)
                .currency(currency);

        if (reference.isEmpty()) {
            return builder.validationError("Missing payment reference").build();
        }
        if (beneficiaryName.isEmpty()) {
            return builder.validationError("Missing beneficiary name").build();
        }
        if (!beneficiaryAccount.matches("\\d{10}")) {
            return builder.validationError("Beneficiary account must be exactly 10 digits").build();
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(rawAmount);
        } catch (NumberFormatException ex) {
            return builder.validationError("Amount is not a valid number: " + rawAmount).build();
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return builder.amount(amount).validationError("Amount must be greater than zero").build();
        }
        builder.amount(amount);

        if (!SUPPORTED_CURRENCIES.contains(currency)) {
            return builder.validationError("Unsupported currency: " + currency).build();
        }

        return builder.build();
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
