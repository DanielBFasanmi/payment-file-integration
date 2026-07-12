package com.danielfasanmi.paymentintegration.route;

import com.danielfasanmi.paymentintegration.model.PaymentRecord;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.dataformat.csv.CsvDataFormat;
import org.apache.camel.model.dataformat.JsonLibrary;
import org.springframework.stereotype.Component;

/**
 * The heart of the ESB demo. Implements the classic enterprise integration flow:
 *
 *   File (CSV) → Split → Validate → Content-Based Router
 *                                       ├── valid   → transform to JSON → deliver to payment API
 *                                       └── invalid → dead-letter directory with error report
 *
 * Patterns demonstrated: Polling Consumer, Splitter, Message Translator,
 * Content-Based Router, Dead Letter Channel, Wire Tap (audit log).
 */
@Component
public class PaymentFileRoute extends RouteBuilder {

    @Override
    public void configure() {

        CsvDataFormat csv = new CsvDataFormat();
        csv.setSkipHeaderRecord(true);

        // Global error handling: anything unexpected lands in the error folder
        errorHandler(deadLetterChannel("file:{{app.dirs.rejected}}?fileName=${file:name.noext}-error.txt")
                .maximumRedeliveries(2)
                .redeliveryDelay(1000)
                .retryAttemptedLogLevel(org.apache.camel.LoggingLevel.WARN));

        // ── Route 1: ingest files from the inbox ─────────────────────────────
        from("file:{{app.dirs.inbox}}?move={{app.dirs.processed}}/${date:now:yyyyMMdd}/${file:name}&readLock=changed")
                .routeId("payment-file-ingest")
                .log("Picked up payment file: ${header.CamelFileName}")
                .unmarshal(csv)
                .split(body())
                    .process("csvRowToPaymentProcessor")
                    .to("direct:route-payment")
                .end()
                .log("Finished processing file: ${header.CamelFileName}");

        // ── Route 2: content-based routing on validation outcome ─────────────
        from("direct:route-payment")
                .routeId("payment-content-router")
                .choice()
                    .when(simple("${body.valid}"))
                        .to("direct:deliver-valid-payment")
                    .otherwise()
                        .to("direct:handle-invalid-payment")
                .end();

        // ── Route 3: valid records → JSON → downstream payment API ───────────
        from("direct:deliver-valid-payment")
                .routeId("payment-delivery")
                .marshal().json(JsonLibrary.Jackson, PaymentRecord.class)
                .log("Delivering valid payment: ${body}")
                .to("{{app.payment-api.endpoint}}");

        // ── Route 4: invalid records → rejected folder with reason ───────────
        from("direct:handle-invalid-payment")
                .routeId("payment-rejection")
                .log(org.apache.camel.LoggingLevel.WARN,
                        "Rejected record from ${body.sourceFile}: ${body.validationError}")
                .setHeader("CamelFileName",
                        simple("${body.sourceFile}-rejected-${date:now:HHmmssSSS}.json"))
                .marshal().json(JsonLibrary.Jackson, PaymentRecord.class)
                .to("file:{{app.dirs.rejected}}");
    }
}
