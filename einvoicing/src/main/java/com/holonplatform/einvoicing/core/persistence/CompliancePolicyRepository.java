package com.holonplatform.einvoicing.core.persistence;

import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;

import java.util.Optional;

/**
 * Persistence contract for {@link CompliancePolicy}. Versioned like
 * {@code WorkflowDefinitionRepository}: {@link #publish} always inserts a new
 * version for the (tenant, jurisdictionCode, documentKind) triple; old
 * versions are kept so documents already pinned to one can still resolve it.
 */
public interface CompliancePolicyRepository {

    /** Publishes {@code policy}, assigning it the next version for its (tenant, jurisdiction, kind) triple. */
    CompliancePolicy publish(CompliancePolicy policy);

    Optional<CompliancePolicy> findLatest(String tenantId, String jurisdictionCode, DocumentKind documentKind);

    Optional<CompliancePolicy> findVersion(String tenantId, String jurisdictionCode, DocumentKind documentKind,
            long version);
}
