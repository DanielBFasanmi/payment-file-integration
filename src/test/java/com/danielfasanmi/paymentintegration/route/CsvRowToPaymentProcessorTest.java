package com.danielfasanmi.paymentintegration.route;

import com.danielfasanmi.paymentintegration.model.PaymentRecord;
import com.danielfasanmi.paymentintegration.processor.CsvRowToPaymentProcessor;
import org.apache.camel.Exchange;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.support.DefaultExchange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvRowToPaymentProcessorTest {

    private CsvRowToPaymentProcessor processor;
    private Exchange exchange;

    @BeforeEach
    void setUp() {
        processor = new CsvRowToPaymentProcessor();
        exchange = new DefaultExchange(new DefaultCamelContext());
        exchange.getIn().setHeader(Exchange.FILE_NAME, "payments-test.csv");
    }

    private PaymentRecord process(List<String> row) throws Exception {
        exchange.getIn().setBody(row);
        processor.process(exchange);
        return exchange.getIn().getBody(PaymentRecord.class);
    }

    @Test
    void validRow_producesValidRecord() throws Exception {
        PaymentRecord record = process(List.of("PAY-001", "Adewale Ogunleye", "0123456789", "150000.00", "NGN"));

        assertThat(record.isValid()).isTrue();
        assertThat(record.getReference()).isEqualTo("PAY-001");
        assertThat(record.getAmount()).isEqualByComparingTo(new BigDecimal("150000.00"));
        assertThat(record.getCurrency()).isEqualTo("NGN");
        assertThat(record.getSourceFile()).isEqualTo("payments-test.csv");
    }

    @Test
    void wrongColumnCount_isRejected() throws Exception {
        PaymentRecord record = process(List.of("PAY-001", "Adewale"));

        assertThat(record.isValid()).isFalse();
        assertThat(record.getValidationError()).contains("Expected 5 columns");
    }

    @Test
    void nonNumericAccount_isRejected() throws Exception {
        PaymentRecord record = process(List.of("PAY-001", "Adewale", "ABC1234567", "100.00", "NGN"));

        assertThat(record.isValid()).isFalse();
        assertThat(record.getValidationError()).contains("10 digits");
    }

    @Test
    void shortAccount_isRejected() throws Exception {
        PaymentRecord record = process(List.of("PAY-001", "Adewale", "12345", "100.00", "NGN"));

        assertThat(record.isValid()).isFalse();
        assertThat(record.getValidationError()).contains("10 digits");
    }

    @Test
    void negativeAmount_isRejected() throws Exception {
        PaymentRecord record = process(List.of("PAY-001", "Adewale", "0123456789", "-50.00", "NGN"));

        assertThat(record.isValid()).isFalse();
        assertThat(record.getValidationError()).contains("greater than zero");
    }

    @Test
    void malformedAmount_isRejected() throws Exception {
        PaymentRecord record = process(List.of("PAY-001", "Adewale", "0123456789", "abc", "NGN"));

        assertThat(record.isValid()).isFalse();
        assertThat(record.getValidationError()).contains("not a valid number");
    }

    @Test
    void unsupportedCurrency_isRejected() throws Exception {
        PaymentRecord record = process(List.of("PAY-001", "Adewale", "0123456789", "100.00", "ZWL"));

        assertThat(record.isValid()).isFalse();
        assertThat(record.getValidationError()).contains("Unsupported currency");
    }

    @Test
    void currencyIsNormalizedToUpperCase() throws Exception {
        PaymentRecord record = process(List.of("PAY-001", "Adewale", "0123456789", "100.00", "ngn"));

        assertThat(record.isValid()).isTrue();
        assertThat(record.getCurrency()).isEqualTo("NGN");
    }
}
