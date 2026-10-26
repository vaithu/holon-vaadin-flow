package com.holonplatform.einvoicing.spring.boot;

import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.SubmissionContext;
import com.holonplatform.einvoicing.api.SubmissionGateway;
import com.holonplatform.einvoicing.api.SubmissionOutcome;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.InvoiceLineReference;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import com.holonplatform.einvoicing.core.persistence.CompliancePolicyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the Spring Boot starter wires the engine correctly: the five
 * Datastore repositories, the {@link JurisdictionProfile} registry and the
 * {@link ComplianceEngine} bean are all built from nothing but a
 * {@link JurisdictionProfile} bean and a {@link javax.sql.DataSource} —
 * never through a raw {@code EntityManager}.
 */
@SpringBootTest(classes = StarterTest.App.class)
class StarterTest {

    private static final String TENANT = "tenant-1";
    private static final String JURISDICTION = "XX";

    @SpringBootApplication
    @EnableTransactionManagement
    static class App {

        @Bean
        JurisdictionProfile jurisdictionProfile() {
            return new JurisdictionProfile() {
                @Override
                public String jurisdictionCode() {
                    return JURISDICTION;
                }

                @Override
                public boolean supports(DocumentKind documentKind) {
                    return true;
                }

                @Override
                public String buildInvoiceCompliancePayload(InvoiceReference invoice, CompliancePolicy policy) {
                    return "payload-for-" + invoice.invoiceId();
                }

                @Override
                public SubmissionGateway submissionGateway() {
                    return new SubmissionGateway() {
                        @Override
                        public SubmissionOutcome submit(SubmissionContext context) {
                            return SubmissionOutcome.accepted("ext-ref-1", "ok");
                        }

                        @Override
                        public SubmissionOutcome checkStatus(SubmissionContext context, String externalReference) {
                            return SubmissionOutcome.accepted(externalReference, "ok");
                        }
                    };
                }
            };
        }
    }

    @Autowired ComplianceEngine engine;
    @Autowired CompliancePolicyRepository policies;

    private static InvoiceReference invoice(String invoiceId) {
        return new InvoiceReference(invoiceId, TENANT, "INV-" + invoiceId, LocalDate.of(2024, 1, 15), "EUR",
                new BigDecimal("121.00"), "seller-tax-id", "buyer-tax-id",
                List.of(new InvoiceLineReference("Widget", BigDecimal.ONE, new BigDecimal("100.00"),
                        new BigDecimal("21.00"), new BigDecimal("121.00"))));
    }

    @Test
    void starterWiresAWorkingEngineFromTheJurisdictionProfileBeanAlone() {
        assertThat(engine).isNotNull();
    }

    @Test
    @Transactional
    void aPublishedPolicyAndARegisteredProfileDriveASubmitThroughTheDatastore() {
        policies.publish(new CompliancePolicy(TENANT, JURISDICTION, DocumentKind.INVOICE_COMPLIANCE, true, null));

        InvoiceComplianceRecord record = engine.submitInvoiceCompliance(TENANT, JURISDICTION, invoice("inv-1"));

        assertThat(record.getStatus()).isEqualTo(ComplianceStatus.ACCEPTED);
        assertThat(record.getExternalReference()).isEqualTo("ext-ref-1");
    }

    @Test
    @Transactional
    void withoutAPublishedPolicyTheEngineReturnsNotRequired() {
        InvoiceComplianceRecord record = engine.submitInvoiceCompliance(TENANT, JURISDICTION, invoice("inv-2"));

        assertThat(record.getStatus()).isEqualTo(ComplianceStatus.NOT_REQUIRED);
    }
}
