package com.holonplatform.einvoicing;

import com.holonplatform.einvoicing.core.model.InvoiceLineReference;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InvoiceReferenceTest {

    @Test
    void blankInvoiceIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new InvoiceReference("", Env.T1, "INV-1",
                LocalDate.now(), "EUR", BigDecimal.TEN, "seller", "buyer", List.of()));
    }

    @Test
    void nullIssueDateIsRejected() {
        assertThrows(NullPointerException.class, () -> new InvoiceReference("inv-1", Env.T1, "INV-1",
                null, "EUR", BigDecimal.TEN, "seller", "buyer", List.of()));
    }

    @Test
    void nullTotalAmountIsRejected() {
        assertThrows(NullPointerException.class, () -> new InvoiceReference("inv-1", Env.T1, "INV-1",
                LocalDate.now(), "EUR", null, "seller", "buyer", List.of()));
    }

    @Test
    void buyerIdentifierMayBeNull() {
        InvoiceReference ref = new InvoiceReference("inv-1", Env.T1, "INV-1", LocalDate.now(), "EUR",
                BigDecimal.TEN, "seller", null, List.of());
        assertNull(ref.buyerIdentifier());
    }

    @Test
    void nullLinesBecomesAnEmptyImmutableList() {
        InvoiceReference ref = new InvoiceReference("inv-1", Env.T1, "INV-1", LocalDate.now(), "EUR",
                BigDecimal.TEN, "seller", "buyer", null);
        assertTrue(ref.lines().isEmpty());
        assertThrows(UnsupportedOperationException.class,
                () -> ref.lines().add(new InvoiceLineReference("x", BigDecimal.ONE, BigDecimal.ONE, null,
                        BigDecimal.ONE)));
    }
}
