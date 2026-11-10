package com.holonplatform.vaadin.flow.spring.boot.test.demo.customers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import com.vaadin.flow.function.SerializablePredicate;


/**
 * In-memory customer store seeded with the Acme CRM mockup data.
 */
public final class Customers {

	public static final String ALL = "All";

	private static final List<Customer> ITEMS = new CopyOnWriteArrayList<>(List.of(
			new Customer("23", "Helix Robotics SE", true, "Munich", "Germany", "EMEA", "DACH", "DE 284 720 91", "T1", "Elena Lindqvist", 14_810, 3, 1_840_000, "Overdue", "14d overdue", "2h ago", "Industrial robotics", 8),
			new Customer("19", "PrahaTech s.r.o.", true, "Prague", "Czechia", "EMEA", "DACH", "CZ 2871 9912", "T1", "Elena Lindqvist", 0, 2, 1_220_000, "Active", "Active", "5h ago", "Electronics", 3),
			new Customer("11", "Lumen Health AG", true, "Vienna", "Austria", "EMEA", "DACH", "AT 484 220 91", "T1", "Maria Schmidt", 42_600, 4, 2_140_000, "Active", "Active", "Yesterday", "Healthcare", 12),
			new Customer("42", "TechGuard Security AG", false, "Berlin", "Germany", "EMEA", "DACH", "DE 312 884 901", "T2", "Maria Schmidt", 8_200, 2, 684_000, "Onboarding", "Onboarding", "3d ago", "Security", 5),
			new Customer("73", "Atelier Tremblay", false, "Lyon", "France", "EMEA", "FR", "FR 401 220 911", "T3", "Maria Schmidt", 0, 1, 186_000, "Active", "Active", "1w ago", "Design", 2),
			new Customer("88", "Northwind Logistics AB", false, "Stockholm", "Sweden", "EMEA", "NORDIC", "SE 556 220 9111", "T2", "Tom Becker", 22_000, 0, 412_000, "Churn-risk", "Churn-risk", "2w ago", "Logistics", 4),
			new Customer("99", "Benelux Maritime BV", false, "Rotterdam", "Netherlands", "EMEA", "BENELUX", "NL 800 220 911 B01", "Prospect", "Tom Becker", 0, 0, 0, "Trial", "Trial · 14d left", "3w ago", "Shipping", 1),
			new Customer("58", "Atlas Aerospace Ltd", false, "London", "United Kingdom", "EMEA", "UK/IE", "UK 824 901 821", "T1", "Elena Lindqvist", 6_400, 1, 1_120_000, "Active", "Active", "2d ago", "Aerospace", 6),
			new Customer("102", "SolarFlex Energy Inc", false, "Austin", "United States", "AMER", "N", "US 47-820 9911", "T2", "Anneliese Brandt", 18_420, 3, 540_000, "Active", "Active", "4d ago", "Energy", 3),
			new Customer("117", "BioNova Diagnostics Pte", false, "Singapore", "Singapore", "APAC", "SEA", "SG 2019 12345K", "T2", "Anneliese Brandt", 0, 1, 328_000, "Onboarding", "Onboarding", "1d ago", "Biotech", 2)));

	private Customers() {
	}

	public static List<Customer> all() {
		return ITEMS;
	}

	public static Optional<Customer> find(String id) {
		return ITEMS.stream().filter(c -> c.getId().equals(id)).findFirst();
	}

	/** Text the listing search matches against. */
	public static String searchText(Customer c) {
		return c.getName() + " " + c.getNumber() + " " + c.getCity() + " " + c.getVat() + " " + c.getOwner();
	}

	/** Quick filters, declared once and shared by the list and the master rail. */
	public static final Map<String, SerializablePredicate<Customer>> CHIPS = chips("All", "★ T1", "★ T2", "Trial",
			"Onboarding", "Overdue", "Churn-risk");
	public static final Map<String, SerializablePredicate<Customer>> RAIL_CHIPS = chips("All", "★ T1", "★ T2", "Trial",
			"Overdue");

	private static Map<String, SerializablePredicate<Customer>> chips(String... labels) {
		Map<String, SerializablePredicate<Customer>> chips = new LinkedHashMap<>();
		for (String label : labels) {
			chips.put(label, "All".equals(label) ? c -> true
					: label.startsWith("★ ") ? c -> label.substring(2).equals(c.getTier())
					: c -> label.equals(c.getStatus()));
		}
		return chips;
	}

	public static long count(String chip) {
		return ITEMS.stream().filter(CHIPS.get(chip)).count();
	}

	public static Customer add(Customer c) {
		c.setId(String.valueOf(ITEMS.stream().mapToInt(x -> Integer.parseInt(x.getId())).max().orElse(0) + 1));
		c.setNumber("C-2026-" + String.format("%04d", Integer.parseInt(c.getId())));
		ITEMS.add(0, c);
		return c;
	}
}
