/*
 * Copyright 2016-2017 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.holonplatform.vaadin.flow.pdf.generator.accounting;

/**
 * How firmly a {@link DunningLetter} asks.
 *
 * <p>
 * Each level carries the wording that goes with it, so a collections run only has to decide how
 * overdue an account is, not how to phrase the letter.
 *
 * @since 12.0.1
 */
public enum DunningLevel {

	/** A courteous nudge, assuming the invoice was simply overlooked. */
	REMINDER("PAYMENT REMINDER", "Friendly reminder",
			"Our records show the following remains unpaid. If payment is already on its way, "
					+ "please accept our thanks and ignore this reminder."),

	/** A firmer request after the first reminder went unanswered. */
	SECOND_NOTICE("SECOND NOTICE", "Second notice",
			"We have not yet received payment for the items below, despite our earlier reminder. "
					+ "Please arrange settlement without further delay."),

	/** The last request before the account is escalated. */
	FINAL_NOTICE("FINAL NOTICE", "Final notice",
			"This is our final request for payment of the items below. Unless settled by the date "
					+ "shown, the account will be passed for collection."),

	/** Notification that the matter has been handed on. */
	LEGAL_ACTION("NOTICE OF COLLECTION", "Legal action",
			"The items below remain unpaid after repeated requests. The account has been referred "
					+ "for recovery and further costs may be added.");

	private final String title;
	private final String label;
	private final String body;

	DunningLevel(String title, String label, String body) {
		this.title = title;
		this.label = label;
		this.body = body;
	}

	/**
	 * Gets the printed heading, e.g. {@code "FINAL NOTICE"}.
	 * @return the title, never <code>null</code>
	 */
	public String title() {
		return title;
	}

	/**
	 * Gets the short caption used in the metadata strip.
	 * @return the label, never <code>null</code>
	 */
	public String label() {
		return label;
	}

	/**
	 * Gets the default letter body for this level, used when the caller does not write their own.
	 * @return the body text, never <code>null</code>
	 */
	public String body() {
		return body;
	}
}
