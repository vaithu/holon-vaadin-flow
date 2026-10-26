package com.holonplatform.einvoicing.core.persistence.memory;

import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.persistence.CompliancePolicyRepository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory policy store. Keeps a per-(tenant, jurisdiction, kind) history of
 * versions so documents pinned to an old version can still resolve it after
 * a republish; mirrors {@code InMemoryWorkflowDefinitionRepository}.
 */
public class InMemoryCompliancePolicyRepository implements CompliancePolicyRepository {

    private final Map<String, CompliancePolicy> latest = new ConcurrentHashMap<>();
    private final Map<String, CompliancePolicy> byVersion = new ConcurrentHashMap<>();

    @Override
    public CompliancePolicy publish(CompliancePolicy policy) {
        long nextVersion = findLatest(policy.getTenantId(), policy.getJurisdictionCode(), policy.getDocumentKind())
                .map(CompliancePolicy::getVersion).orElse(0L) + 1;
        CompliancePolicy versioned = new CompliancePolicy(policy.getTenantId(), policy.getJurisdictionCode(),
                policy.getDocumentKind(), policy.isRequired(), policy.getRulesConfig(), nextVersion);
        latest.put(key(versioned.getTenantId(), versioned.getJurisdictionCode(), versioned.getDocumentKind()), versioned);
        byVersion.put(versionKey(versioned.getTenantId(), versioned.getJurisdictionCode(), versioned.getDocumentKind(),
                nextVersion), versioned);
        return versioned;
    }

    @Override
    public Optional<CompliancePolicy> findLatest(String tenantId, String jurisdictionCode, DocumentKind documentKind) {
        return Optional.ofNullable(latest.get(key(tenantId, jurisdictionCode, documentKind)));
    }

    @Override
    public Optional<CompliancePolicy> findVersion(String tenantId, String jurisdictionCode, DocumentKind documentKind,
            long version) {
        return Optional.ofNullable(byVersion.get(versionKey(tenantId, jurisdictionCode, documentKind, version)));
    }

    private static String key(String tenantId, String jurisdictionCode, DocumentKind documentKind) {
        return tenantId + '\u0000' + jurisdictionCode + '\u0000' + documentKind;
    }

    private static String versionKey(String tenantId, String jurisdictionCode, DocumentKind documentKind, long version) {
        return key(tenantId, jurisdictionCode, documentKind) + '\u0000' + version;
    }
}
