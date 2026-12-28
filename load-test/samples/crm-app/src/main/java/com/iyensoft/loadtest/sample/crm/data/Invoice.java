package com.iyensoft.loadtest.sample.crm.data;

import java.time.Instant;

public record Invoice(long id, String number, String customerName, long totalCents, int lines, String username,
		Instant createdAt) {
}
