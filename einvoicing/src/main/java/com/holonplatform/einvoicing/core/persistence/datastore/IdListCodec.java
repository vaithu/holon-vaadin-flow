package com.holonplatform.einvoicing.core.persistence.datastore;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes a {@code List<String>} of linked document ids as a single
 * comma-separated text column (e.g. {@code InvoiceComplianceRecord#getTransportDocumentIds()}).
 * Deliberately tiny and dependency-free, like the workflow engine's codecs;
 * assumes ids never contain a comma (true for UUIDs and typical app-generated keys).
 */
final class IdListCodec {

    private IdListCodec() {
    }

    static String toText(List<String> ids) {
        return (ids == null || ids.isEmpty()) ? null : String.join(",", ids);
    }

    static List<String> fromText(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> ids = new ArrayList<>();
        for (String id : text.split(",")) {
            if (!id.isBlank()) {
                ids.add(id);
            }
        }
        return ids;
    }
}
