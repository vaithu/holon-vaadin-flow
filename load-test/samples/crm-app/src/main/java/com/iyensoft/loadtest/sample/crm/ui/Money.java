package com.iyensoft.loadtest.sample.crm.ui;

import java.util.Locale;

final class Money {

	private Money() {
	}

	static String format(long cents) {
		return String.format(Locale.US, "$%,.2f", cents / 100.0);
	}
}
