package com.holonplatform.einvoicing.core.model;

import com.holonplatform.einvoicing.api.DocumentKind;

/**
 * A published, tenant- and jurisdiction-scoped compliance configuration for
 * one {@link DocumentKind}: whether the jurisdiction requires it at all, and
 * an opaque, jurisdiction-defined rules payload (e.g. JSON) that the matching
 * {@code JurisdictionProfile} interprets — this module never parses it.
 * <p>
 * Versioned exactly like {@code WorkflowDefinition}: publishing bumps the
 * version for the (tenant, jurisdictionCode, documentKind) triple; old
 * versions are kept so a document already pinned to one keeps using the
 * rules that were active when it started, immune to later republishes.
 */
public final class CompliancePolicy {

    private final String tenantId;
    private final String jurisdictionCode;
    private final DocumentKind documentKind;
    private final boolean required;
    private final String rulesConfig;
    private final long version;

    public CompliancePolicy(String tenantId, String jurisdictionCode, DocumentKind documentKind,
            boolean required, String rulesConfig) {
        this(tenantId, jurisdictionCode, documentKind, required, rulesConfig, 1L);
    }

    public CompliancePolicy(String tenantId, String jurisdictionCode, DocumentKind documentKind,
            boolean required, String rulesConfig, long version) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must not be blank");
        }
        if (jurisdictionCode == null || jurisdictionCode.isBlank()) {
            throw new IllegalArgumentException("jurisdictionCode must not be blank");
        }
        if (documentKind == null) {
            throw new IllegalArgumentException("documentKind must not be null");
        }
        if (version < 1) {
            throw new IllegalArgumentException("version must be >= 1, was " + version);
        }
        this.tenantId = tenantId;
        this.jurisdictionCode = jurisdictionCode;
        this.documentKind = documentKind;
        this.required = required;
        this.rulesConfig = rulesConfig;
        this.version = version;
    }

    /** Convenience: a policy that marks {@code documentKind} as not required for this jurisdiction. */
    public static CompliancePolicy notRequired(String tenantId, String jurisdictionCode, DocumentKind documentKind) {
        return new CompliancePolicy(tenantId, jurisdictionCode, documentKind, false, null);
    }

    public String getTenantId() { return tenantId; }
    public String getJurisdictionCode() { return jurisdictionCode; }
    public DocumentKind getDocumentKind() { return documentKind; }
    public boolean isRequired() { return required; }
    public String getRulesConfig() { return rulesConfig; }
    public long getVersion() { return version; }
}
