package com.iyensoft.vaadin.flow.io.format;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

/**
 * Office Open XML spreadsheet format.
 *
 * <p>
 * Writing uses POI's streaming {@code SXSSFWorkbook}, which keeps only a sliding window of rows in
 * memory, so exports scale to large result sets. Reading uses the standard workbook model, which
 * loads the sheet into memory; imports are therefore bounded by heap and very large data sets are
 * better delivered as CSV.
 * </p>
 *
 * @since 12.0.1
 */
final class XlsxFormat implements TabularFormat {

	private static final long serialVersionUID = 1L;

	static final XlsxFormat INSTANCE = new XlsxFormat();

	/** Rows kept in memory by the streaming writer before being flushed to disk. */
	private static final int STREAMING_WINDOW = 200;

	private static final String DATA_SHEET = "Data";
	private static final String GUIDANCE_SHEET = "How to fill this in";

	private XlsxFormat() {
	}

	@Override
	public String getId() {
		return "xlsx";
	}

	@Override
	public String getDisplayName() {
		return "Excel (.xlsx)";
	}

	@Override
	public String getDescription() {
		return "A real Excel workbook with the data on a \"Data\" sheet and the instructions on a "
				+ "separate sheet. Best if you will edit the file by hand before importing it back.";
	}

	@Override
	public String getFileExtension() {
		return "xlsx";
	}

	@Override
	public String getContentType() {
		return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
	}

	@Override
	public TabularReader createReader(InputStream in) throws IOException {
		return new XlsxReader(in);
	}

	@Override
	public TabularWriter createWriter(OutputStream out) {
		return new XlsxWriter(out);
	}

	@Override
	public long countDataRows(Path file) {
		try (InputStream in = Files.newInputStream(file); Workbook workbook = WorkbookFactory.create(in)) {
			final Sheet sheet = resolveDataSheet(workbook);
			if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
				return 0;
			}
			// getLastRowNum() is 0-based and includes the header row
			return Math.max(0, sheet.getLastRowNum());
		} catch (IOException | RuntimeException e) {
			return -1;
		}
	}

	/**
	 * Resolve the sheet holding the data. A template round-trips with a guidance sheet alongside
	 * the data sheet, so prefer the named data sheet and fall back to the first sheet that is not
	 * the guidance sheet.
	 */
	private static Sheet resolveDataSheet(Workbook workbook) {
		final Sheet named = workbook.getSheet(DATA_SHEET);
		if (named != null) {
			return named;
		}
		for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
			final Sheet sheet = workbook.getSheetAt(i);
			if (!GUIDANCE_SHEET.equals(sheet.getSheetName())) {
				return sheet;
			}
		}
		return null;
	}

	// =========================================================================
	// Reader
	// =========================================================================

	private static final class XlsxReader implements TabularReader {

		private final Workbook workbook;
		private final DataFormatter formatter = new DataFormatter();
		private final Iterator<Row> rows;

		private List<String> headers;
		private List<String> currentRow = List.of();
		private long currentRowNumber;

		XlsxReader(InputStream in) throws IOException {
			this.workbook = WorkbookFactory.create(in);
			final Sheet sheet = resolveDataSheet(workbook);
			this.rows = sheet == null ? List.<Row>of().iterator() : sheet.iterator();
		}

		@Override
		public List<String> getHeaders() throws IOException {
			if (headers == null) {
				while (rows.hasNext()) {
					final Row row = rows.next();
					final List<String> values = toValues(row, row.getLastCellNum());
					if (!CsvFormat.isBlank(values)) {
						headers = List.copyOf(values);
						return headers;
					}
				}
				throw new IOException("The file is empty: a header row listing the column names is required.");
			}
			return headers;
		}

		@Override
		public boolean next() throws IOException {
			getHeaders();
			while (rows.hasNext()) {
				final Row row = rows.next();
				final List<String> values = toValues(row, headers.size());
				if (CsvFormat.isBlank(values)) {
					continue;
				}
				currentRow = CsvFormat.pad(values, headers.size());
				// POI row indexes are 0-based; spreadsheet row numbers shown to the user are 1-based
				currentRowNumber = row.getRowNum() + 1L;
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
			workbook.close();
		}

		private List<String> toValues(Row row, int width) {
			final int size = Math.max(0, width);
			final List<String> values = new ArrayList<>(size);
			for (int i = 0; i < size; i++) {
				values.add(toStringValue(row.getCell(i)));
			}
			return values;
		}

		/**
		 * Render a cell the way the user sees it in Excel, with one deliberate exception: dates and
		 * timestamps are emitted in ISO form so that parsing never depends on the author's locale
		 * or on the cell's display format.
		 */
		private String toStringValue(Cell cell) {
			if (cell == null) {
				return "";
			}
			final CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType()
					: cell.getCellType();
			if (type == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
				final LocalDateTime dateTime = cell.getLocalDateTimeCellValue();
				if (dateTime == null) {
					return "";
				}
				return dateTime.toLocalTime().equals(java.time.LocalTime.MIDNIGHT)
						? dateTime.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
						: dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
			}
			return formatter.formatCellValue(cell).trim();
		}
	}

	// =========================================================================
	// Writer
	// =========================================================================

	private static final class XlsxWriter implements TabularWriter {

		private final OutputStream out;
		private final SXSSFWorkbook workbook;
		private final Sheet dataSheet;

		private int nextRow;

		XlsxWriter(OutputStream out) {
			this.out = out;
			this.workbook = new SXSSFWorkbook(STREAMING_WINDOW);
			this.workbook.setCompressTempFiles(true);
			this.dataSheet = workbook.createSheet(DATA_SHEET);
		}

		@Override
		public void writeHeader(List<String> headers) {
			final Row row = dataSheet.createRow(nextRow++);
			for (int i = 0; i < headers.size(); i++) {
				row.createCell(i).setCellValue(headers.get(i));
			}
			dataSheet.createFreezePane(0, 1);
		}

		@Override
		public void writeRow(List<String> values) {
			final Row row = dataSheet.createRow(nextRow++);
			for (int i = 0; i < values.size(); i++) {
				final String value = values.get(i);
				row.createCell(i).setCellValue(value == null ? "" : value);
			}
		}

		@Override
		public void writeGuidance(String title, List<List<String>> rows) {
			final Sheet sheet = workbook.createSheet(GUIDANCE_SHEET);
			int index = 0;
			final Row titleRow = sheet.createRow(index++);
			titleRow.createCell(0).setCellValue(title);
			index++;
			for (List<String> values : rows) {
				final Row row = sheet.createRow(index++);
				for (int i = 0; i < values.size(); i++) {
					row.createCell(i).setCellValue(values.get(i));
				}
			}
		}

		@Override
		public void finish() throws IOException {
			workbook.write(out);
			out.flush();
		}

		@Override
		public void close() throws IOException {
			try {
				// removes the temporary files backing the streaming window
				workbook.dispose();
				workbook.close();
			} finally {
				out.close();
			}
		}
	}

}
