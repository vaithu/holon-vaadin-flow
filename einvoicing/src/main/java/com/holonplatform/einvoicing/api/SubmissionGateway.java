package com.holonplatform.einvoicing.api;

/**
 * Jurisdiction-specific integration point that actually talks to an external
 * system (a tax authority's e-invoicing network, a customs/transport
 * platform, ...). The engine never talks to any external system directly —
 * every call goes through whichever {@code SubmissionGateway} the active
 * {@link JurisdictionProfile} selects, so no jurisdiction's wire protocol
 * leaks into this module.
 * <p>
 * Implementations are supplied by applications (or by separate,
 * jurisdiction-specific add-on modules); this module ships only
 * {@code NoopSubmissionGateway}, for jurisdictions that need no external
 * call (e.g. self-certification regimes) and for tests.
 */
public interface SubmissionGateway {

    /** Submits {@code context.payload()} and returns the jurisdiction's outcome. */
    SubmissionOutcome submit(SubmissionContext context);

    /**
     * Polls the jurisdiction for the current status of a previously submitted
     * document, identified by the {@code externalReference} an earlier
     * {@link #submit(SubmissionContext)} call returned. Gateways that report
     * the final outcome synchronously from {@link #submit} may implement this
     * as returning the same outcome again.
     */
    SubmissionOutcome checkStatus(SubmissionContext context, String externalReference);
}
