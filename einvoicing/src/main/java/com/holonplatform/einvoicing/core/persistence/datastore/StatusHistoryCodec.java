package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.StatusHistoryEntry;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.nio.charset.StandardCharsets;

/**
 * Reads and writes a {@code List<StatusHistoryEntry>} as a single text column,
 * one entry per line: {@code status<TAB>timestamp<TAB>base64(note)}. The note
 * is Base64-encoded so arbitrary free text (including tabs and newlines)
 * round-trips without escaping logic. Deliberately tiny and dependency-free,
 * like the workflow engine's rule/stage codecs.
 */
final class StatusHistoryCodec {

    private static final String FIELD_SEPARATOR = "\t";
    private static final String LINE_SEPARATOR = "\n";

    private StatusHistoryCodec() {
    }

    static String toText(List<StatusHistoryEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                sb.append(LINE_SEPARATOR);
            }
            StatusHistoryEntry e = entries.get(i);
            sb.append(e.status().name()).append(FIELD_SEPARATOR)
                    .append(e.timestamp().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)).append(FIELD_SEPARATOR)
                    .append(e.note() == null ? "" : Base64.getEncoder()
                            .encodeToString(e.note().getBytes(StandardCharsets.UTF_8)));
        }
        return sb.toString();
    }

    static List<StatusHistoryEntry> fromText(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<StatusHistoryEntry> entries = new ArrayList<>();
        for (String line : text.split(LINE_SEPARATOR)) {
            if (line.isBlank()) {
                continue;
            }
            String[] fields = line.split(FIELD_SEPARATOR, -1);
            ComplianceStatus status = ComplianceStatus.valueOf(fields[0]);
            LocalDateTime timestamp = LocalDateTime.parse(fields[1], DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            String note = (fields.length > 2 && !fields[2].isEmpty())
                    ? new String(Base64.getDecoder().decode(fields[2]), StandardCharsets.UTF_8)
                    : null;
            entries.add(new StatusHistoryEntry(status, timestamp, note));
        }
        return entries;
    }
}
