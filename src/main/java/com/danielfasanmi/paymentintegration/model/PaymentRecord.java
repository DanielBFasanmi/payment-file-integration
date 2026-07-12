package com.danielfasanmi.paymentintegration.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * A single payment instruction parsed from an inbound CSV file.
 * CSV columns: reference,beneficiaryName,beneficiaryAccount,amount,currency
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRecord {

    private String reference;
    private String beneficiaryName;
    private String beneficiaryAccount;
    private BigDecimal amount;
    private String currency;

    /** Populated during validation when the record fails a rule. */
    private String validationError;

    /** Name of the source file this record came from (for traceability). */
    private String sourceFile;

    public boolean isValid() {
        return validationError == null;
    }
}
