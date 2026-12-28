package com.iyensoft.loadtest.sample.crm.data;

/**
 * Grid filter. {@code status == null} means all statuses.
 */
public record CustomerFilter(String text, String status) {

	public static final CustomerFilter NONE = new CustomerFilter(null, null);

	public String likePattern() {
		if (text == null || text.isBlank()) {
			return null;
		}
		String escaped = text.trim().toLowerCase(java.util.Locale.ROOT)
				.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
		return "%" + escaped + "%";
	}
}
