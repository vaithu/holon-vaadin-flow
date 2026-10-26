package com.holonplatform.einvoicing.core.engine;

import com.holonplatform.einvoicing.api.SubmissionContext;
import com.holonplatform.einvoicing.api.SubmissionGateway;
import com.holonplatform.einvoicing.api.SubmissionOutcome;

/**
 * No-op {@link SubmissionGateway}: accepts every submission immediately,
 * without any external call, echoing the payload back as the response and
 * using a generated reference. Intended for jurisdictions that require no
 * external submission (e.g. self-certification regimes) and for tests; apps
 * integrating with a real jurisdiction supply their own gateway instead.
 */
public final class NoopSubmissionGateway implements SubmissionGateway {

    @Override
    public SubmissionOutcome submit(SubmissionContext context) {
        return SubmissionOutcome.accepted("local-" + java.util.UUID.randomUUID(), context.payload());
    }

    @Override
    public SubmissionOutcome checkStatus(SubmissionContext context, String externalReference) {
        return SubmissionOutcome.accepted(externalReference, context.payload());
    }
}
