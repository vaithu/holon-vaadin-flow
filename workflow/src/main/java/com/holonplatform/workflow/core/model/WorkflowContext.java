package com.holonplatform.workflow.core.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-call context threaded through the engine, rule evaluation and
 * validators. Carries the acting tenant/user plus a free-form attribute bag
 * apps can populate (e.g. the requester's department or role) for use by
 * custom {@code ApprovalRule}s.
 */
public final class WorkflowContext {

    private final String tenantId;
    private final String userId;
    private final Map<String, Object> attributes = new HashMap<>();

    public WorkflowContext(String tenantId, String userId) {
        this.tenantId = tenantId;
        this.userId = userId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getUserId() {
        return userId;
    }

    public WorkflowContext withAttribute(String key, Object value) {
        attributes.put(key, value);
        return this;
    }

    public Object getAttribute(String key) {
        return attributes.get(key);
    }

    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key, Class<T> type) {
        return (T) attributes.get(key);
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }
}
