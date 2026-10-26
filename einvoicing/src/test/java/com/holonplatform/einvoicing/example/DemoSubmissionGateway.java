package com.holonplatform.einvoicing.example;

import com.holonplatform.einvoicing.api.SubmissionContext;
import com.holonplatform.einvoicing.api.SubmissionGateway;
import com.holonplatform.einvoicing.api.SubmissionOutcome;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A worked, self-contained {@link SubmissionGateway} example for a fictional
 * jurisdiction ("DEMO" — see {@link DemoJurisdictionProfile}), used by
 * {@code DemoJurisdictionExampleTest}.
 * <p>
 * In a real add-on module this class would call out over the network (e.g.
 * with {@code java.net.http.HttpClient}, or a jurisdiction-provided SDK) to
 * submit {@code context.payload()} and parse that system's response into a
 * {@link SubmissionOutcome}. To keep this example dependency-free and
 * hermetic, it simulates that remote system in memory instead: every
 * {@link #submit(SubmissionContext)} call is accepted, is given a
 * jurisdiction-style reference, and its outcome is remembered so that a later
 * {@link #checkStatus(SubmissionContext, String)} call — exactly the shape a
 * real polling gateway would have — returns the same, already-known outcome.
 */
public final class DemoSubmissionGateway implements SubmissionGateway {

    private final AtomicLong referenceSequence = new AtomicLong();
    private final Map<String, SubmissionOutcome> outcomesByReference = new ConcurrentHashMap<>();

    @Override
    public SubmissionOutcome submit(SubmissionContext context) {
        // A real gateway would POST context.payload() here and map that system's response
        // to a SubmissionOutcome; this demo always accepts and mints a reference instead.
        String externalReference = "DEMO-" + context.documentKind() + "-" + referenceSequence.incrementAndGet();
        SubmissionOutcome outcome = SubmissionOutcome.accepted(externalReference,
                "{\"acknowledged\":true,\"reference\":\"" + externalReference + "\"}");
        outcomesByReference.put(externalReference, outcome);
        return outcome;
    }

    @Override
    public SubmissionOutcome checkStatus(SubmissionContext context, String externalReference) {
        // A real gateway would poll the jurisdiction for externalReference's current status;
        // this demo simply replays the outcome it already recorded for it in submit(...).
        SubmissionOutcome known = outcomesByReference.get(externalReference);
        return (known != null) ? known : SubmissionOutcome.failed("unknown reference: " + externalReference);
    }
}
