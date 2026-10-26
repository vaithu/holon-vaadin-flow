package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.persistence.CompliancePolicyRepository;
import com.holonplatform.einvoicing.exception.ComplianceConcurrencyException;

import java.util.Optional;
import java.util.UUID;

/**
 * Holon {@link Datastore}-backed policy store. Each {@link #publish} inserts a
 * new row with a bumped {@code policyVersion}; old rows are kept indefinitely
 * so documents pinned to an older version can still resolve it. The "latest"
 * lookup finds the highest {@code policyVersion} for the (tenant,
 * jurisdiction, kind) triple.
 */
public class DatastoreCompliancePolicyRepository implements CompliancePolicyRepository {

    private static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    private static final PathProperty<String> JURISDICTION_CODE =
            PathProperty.create("jurisdictionCode", String.class);
    private static final PathProperty<DocumentKind> DOCUMENT_KIND =
            PathProperty.create("documentKind", DocumentKind.class);
    private static final PathProperty<Long> POLICY_VERSION = PathProperty.create("policyVersion", Long.class);

    private final BeanDatastoreHelper<CompliancePolicyEntity> policies;

    public DatastoreCompliancePolicyRepository(Datastore datastore) {
        this.policies = BeanDatastoreHelper.of(datastore, CompliancePolicyEntity.class);
    }

    @Override
    public CompliancePolicy publish(CompliancePolicy policy) {
        long nextVersion = currentMaxVersion(policy.getTenantId(), policy.getJurisdictionCode(),
                policy.getDocumentKind()) + 1;
        CompliancePolicy versioned = new CompliancePolicy(policy.getTenantId(), policy.getJurisdictionCode(),
                policy.getDocumentKind(), policy.isRequired(), policy.getRulesConfig(), nextVersion);
        try {
            policies.insert(CompliancePolicyEntity.from(UUID.randomUUID().toString(), versioned));
            return versioned;
        } catch (RuntimeException e) {
            if (DatastoreSupport.isConstraintViolation(e) || DatastoreSupport.isConcurrencyFailure(e)) {
                // A concurrent caller claimed this version first. The caller should retry.
                throw new ComplianceConcurrencyException("Compliance policy was changed by someone else; retry", e);
            }
            throw e;
        }
    }

    @Override
    public Optional<CompliancePolicy> findLatest(String tenantId, String jurisdictionCode,
            DocumentKind documentKind) {
        return policies.findFirst(TENANT_ID.eq(tenantId).and(JURISDICTION_CODE.eq(jurisdictionCode))
                        .and(DOCUMENT_KIND.eq(documentKind)), POLICY_VERSION.desc())
                .map(CompliancePolicyEntity::toModel);
    }

    @Override
    public Optional<CompliancePolicy> findVersion(String tenantId, String jurisdictionCode,
            DocumentKind documentKind, long version) {
        return policies.findFirst(TENANT_ID.eq(tenantId).and(JURISDICTION_CODE.eq(jurisdictionCode))
                        .and(DOCUMENT_KIND.eq(documentKind)).and(POLICY_VERSION.eq(version)))
                .map(CompliancePolicyEntity::toModel);
    }

    private long currentMaxVersion(String tenantId, String jurisdictionCode, DocumentKind documentKind) {
        return policies.findFirst(TENANT_ID.eq(tenantId).and(JURISDICTION_CODE.eq(jurisdictionCode))
                        .and(DOCUMENT_KIND.eq(documentKind)), POLICY_VERSION.desc())
                .map(CompliancePolicyEntity::getPolicyVersion)
                .orElse(0L);
    }
}
