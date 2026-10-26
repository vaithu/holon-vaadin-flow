package com.iyensoft.vaadin.flow.io.format;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PushbackInputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/**
 * Comma-separated values format, read and written as UTF-8 with a BOM on output so that Excel
 * opens non-ASCII data correctly.
 *
 * <p>
 * Lines starting with {@code #} are treated as comments and skipped on import, which is how the
 * import template carries its format guidance in a file that is still directly importable.
 * </p>
 *
 * @since 12.0.1
 */
final class CsvFormat implements TabularFormat {

	private static final long serialVersionUID = 1L;

	static final CsvFormat INSTANCE = new CsvFormat();

	private static final char COMMENT_MARKER = '#';

	private static final byte[] UTF8_BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };

	private CsvFormat() {
	}

	private static CSVFormat csvFormat() {
		return CSVFormat.DEFAULT.builder().setCommentMarker(COMMENT_MARKER).setIgnoreEmptyLines(true)
				.setTrim(true).build();
	}

	@Override
	public String getId() {
		return "csv";
	}

	@Override
	public String getDisplayName() {
		return "CSV (.csv)";
	}

	@Override
	public String getDescription() {
		return "Plain text, one record per line. Opens anywhere — Excel, Google Sheets, Numbers, "
				+ "or any text editor. Best for very large files and for loading into other systems.";
	}

	@Override
	public String getFileExtension() {
		return "csv";
	}

	@Override
	public String getContentType() {
		return "text/csv; charset=UTF-8";
	}

	@Override
	public TabularReader createReader(InputStream in) throws IOException {
		return new CsvReader(openReader(in));
	}

	@Override
	public TabularWriter createWriter(OutputStream out) throws IOException {
		out.write(UTF8_BOM);
		return new CsvWriter(new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8)));
	}

	@Override
	public long countDataRows(Path file) {
		try (Reader reader = openReader(Files.newInputStream(file));
				CSVParser parser = csvFormat().parse(reader)) {
			long records = 0;
			for (@SuppressWarnings("unused")
			CSVRecord ignored : parser) {
				records++;
			}
			// the header is one of the records; a file with only a header has zero data rows
			return Math.max(0, records - 1);
		} catch (IOException | RuntimeException e) {
			return -1;
		}
	}

	/**
	 * Open a UTF-8 reader, transparently skipping a byte order mark if present. Without this, the
	 * first header of a file saved by Excel would be read as {@code "\uFEFFid"} and never match.
	 */
	private static Reader openReader(InputStream in) throws IOException {
		final PushbackInputStream pushback = new PushbackInputStream(in, UTF8_BOM.length);
		final byte[] head = new byte[UTF8_BOM.length];
		final int read = pushback.readNBytes(head, 0, UTF8_BOM.length);
		final boolean isBom = read == UTF8_BOM.length && Arrays.equals(head, UTF8_BOM);
		if (read > 0 && !isBom) {
			pushback.unread(head, 0, read);
		}
		return new InputStreamReader(pushback, StandardCharsets.UTF_8);
	}

	// =========================================================================
	// Reader
	// =========================================================================

	private static final class CsvReader implements TabularReader {

		private final Reader reader;
		private final CSVParser parser;
		private final Iterator<CSVRecord> records;

		private List<String> headers;
		private List<String> currentRow = List.of();
		private long currentRowNumber;

		CsvReader(Reader reader) throws IOException {
			this.reader = reader;
			this.parser = csvFormat().parse(reader);
			this.records = parser.iterator();
		}

		@Override
		public List<String> getHeaders() throws IOException {
			if (headers == null) {
				if (!records.hasNext()) {
					throw new IOException("The file is empty: a header row listing the column names is required.");
				}
				headers = Collections.unmodifiableList(toValues(records.next()));
			}
			return headers;
		}

		@Override
		public boolean next() throws IOException {
			getHeaders();
			while (records.hasNext()) {
				final CSVRecord record = records.next();
				final List<String> values = toValues(record);
				if (isBlank(values)) {
					continue;
				}
				currentRow = pad(values, headers.size());
				currentRowNumber = parser.getCurrentLineNumber();
				return true;
			}
			return false;
		}

		@Override
		public List<String> getRow() {
			return currentRow;
		}

		@Override
		public long getRowNumber() {
			return currentRowNumber;
		}

		@Override
		public void close() throws IOException {
			try {
				parser.close();
			} finally {
				reader.close();
			}
		}

		private static List<String> toValues(CSVRecord record) {
			final List<String> values = new ArrayList<>(record.size());
			record.forEach(values::add);
			return values;
		}
	}

	// =========================================================================
	// Writer
	// =========================================================================

	private static final class CsvWriter implements TabularWriter {

		private final Writer writer;
		private final CSVPrinter printer;

		CsvWriter(Writer writer) throws IOException {
			this.writer = writer;
			this.printer = new CSVPrinter(writer, csvFormat());
		}

		@Override
		public void writeHeader(List<String> headers) throws IOException {
			printer.printRecord(headers);
		}

		@Override
		public void writeRow(List<String> values) throws IOException {
			printer.printRecord(values);
		}

		@Override
		public void writeGuidance(String title, List<List<String>> rows) throws IOException {
			printer.printComment(title);
			for (List<String> row : rows) {
				printer.printComment(String.join("  |  ", row));
			}
			printer.printComment("Delete nothing above: lines starting with '#' are ignored on import.");
		}

		@Override
		public void finish() throws IOException {
			printer.flush();
			writer.flush();
		}

		@Override
		public void close() throws IOException {
			try {
				printer.close(true);
			} finally {
				writer.close();
			}
		}
	}

	// =========================================================================
	// Shared helpers
	// =========================================================================

	static boolean isBlank(List<String> values) {
		return values.stream().allMatch(v -> v == null || v.isBlank());
	}

	static List<String> pad(List<String> values, int size) {
		if (values.size() >= size) {
			return List.copyOf(values);
		}
		final List<String> padded = new ArrayList<>(values);
		while (padded.size() < size) {
			padded.add("");
		}
		return Collections.unmodifiableList(padded);
	}

}
