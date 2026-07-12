package com.danielfasanmi.paymentintegration.service;

import com.danielfasanmi.paymentintegration.model.PaymentRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A mock downstream "core payment system" endpoint, so the whole demo runs
 * self-contained with no external dependencies. In a real deployment this
 * would be a separate system; the Camel route only knows its URL.
 */
@RestController
@RequestMapping("/mock-payment-api")
@Slf4j
public class MockPaymentApiController {

    private final List<PaymentRecord> receivedPayments = new CopyOnWriteArrayList<>();

    @PostMapping("/payments")
    public ResponseEntity<String> receivePayment(@RequestBody PaymentRecord record) {
        receivedPayments.add(record);
        log.info("Mock payment API received: reference={}, amount={} {}",
                record.getReference(), record.getAmount(), record.getCurrency());
        return ResponseEntity.ok("ACCEPTED:" + record.getReference());
    }

    @PostMapping("/payments/count")
    public ResponseEntity<Integer> count() {
        return ResponseEntity.ok(receivedPayments.size());
    }
}
