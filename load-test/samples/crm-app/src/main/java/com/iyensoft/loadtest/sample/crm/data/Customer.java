package com.iyensoft.loadtest.sample.crm.data;

import java.time.Instant;

public record Customer(long id, String name, String email, String city, String status, int creditLimit,
		int version, Instant updatedAt) {
}
