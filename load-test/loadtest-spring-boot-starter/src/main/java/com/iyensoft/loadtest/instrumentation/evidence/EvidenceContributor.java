package com.iyensoft.loadtest.instrumentation.evidence;

/**
 * Contributes one named section to {@code /actuator/loadtestevidence}. The load-testing control
 * plane snapshots the endpoint before and after every run, so a contributor should return cumulative
 * counters and current gauges that prove the run exercised real server-side work (sessions created,
 * rows written, transactions committed, ...).
 *
 * <p>Applications add their own business evidence by declaring a bean of this type; the starter
 * contributes {@code vaadin}, {@code database} and {@code jvm}.
 */
public interface EvidenceContributor {

	/** Section name (key in the evidence document). Must be unique. */
	String name();

	/**
	 * Current evidence; any JSON-serialisable value (map, record, number, ...). Must not contain
	 * credentials, session identifiers or personal data: evidence is stored with the run results.
	 */
	Object evidence() throws Exception;
}
