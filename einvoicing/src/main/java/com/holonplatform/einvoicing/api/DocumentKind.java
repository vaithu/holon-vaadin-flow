package com.holonplatform.einvoicing.api;

/**
 * The two, deliberately independent, compliance concerns this module tracks.
 * Neither implies the other: an {@link #INVOICE_COMPLIANCE} record never
 * requires a {@link #TRANSPORT} document to exist, and vice-versa. A
 * jurisdiction profile may support one, the other, or both.
 */
public enum DocumentKind {

    /** Registration, clearance or reporting of a business invoice to a tax/regulatory authority. */
    INVOICE_COMPLIANCE,

    /** Goods-movement / consignment documentation (e.g. a transport or delivery note). */
    TRANSPORT
}
