package com.holonplatform.einvoicing;

import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CompliancePolicyTest {

    @Test
    void convenienceConstructorDefaultsVersionToOne() {
        CompliancePolicy policy = new CompliancePolicy(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE,
                true, "{}");
        assertEquals(1L, policy.getVersion());
    }

    @Test
    void notRequiredFactoryProducesAnUnrequiredPolicy() {
        CompliancePolicy policy = CompliancePolicy.notRequired(Env.T1, Env.JURISDICTION,
                DocumentKind.TRANSPORT);
        assertFalse(policy.isRequired());
        assertNull(policy.getRulesConfig());
        assertEquals(1L, policy.getVersion());
    }

    @Test
    void versionBelowOneIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new CompliancePolicy(Env.T1, Env.JURISDICTION,
                DocumentKind.INVOICE_COMPLIANCE, true, null, 0L));
    }

    @Test
    void blankTenantIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new CompliancePolicy(" ", Env.JURISDICTION,
                DocumentKind.INVOICE_COMPLIANCE, true, null));
    }

    @Test
    void nullDocumentKindIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new CompliancePolicy(Env.T1, Env.JURISDICTION,
                null, true, null));
    }
}
