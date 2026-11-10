package com.holonplatform.vaadin.flow.spring.boot.test.demo.products;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import com.vaadin.flow.function.SerializablePredicate;

/**
 * In-memory product catalogue.
 */
public final class Products {

	private static final List<Product> ITEMS = new CopyOnWriteArrayList<>(List.of(
			new Product("1042", "Servo drive SD-400", "Drives", "Siemens AG", "Munich", 1_240, 86, 20, "Active"),
			new Product("1043", "Robot arm RA-6 (6-axis)", "Robotics", "KUKA AG", "Augsburg", 38_900, 4, 5, "Low stock"),
			new Product("1051", "PLC controller C-200", "Controllers", "Beckhoff", "Verl", 2_180, 140, 30, "Active"),
			new Product("1060", "Vision sensor VS-12", "Sensors", "Sick AG", "Waldkirch", 690, 12, 25, "Low stock"),
			new Product("1077", "Safety light curtain LC-90", "Safety", "Pilz GmbH", "Ostfildern", 1_420, 38, 10, "Active"),
			new Product("1081", "Gripper GX-2", "Robotics", "Schunk", "Lauffen", 2_960, 0, 6, "Discontinued"),
			new Product("1094", "HMI panel 15\"", "Controllers", "Siemens AG", "Munich", 3_450, 22, 8, "Active"),
			new Product("1102", "Conveyor module CM-1", "Handling", "Interroll", "Wassenberg", 5_800, 9, 4, "Draft")));

	/** Quick filters shared by the list and the master rail. */
	public static final Map<String, SerializablePredicate<Product>> CHIPS = chips("All", "Active", "Low stock",
			"Discontinued", "Draft");

	private Products() {
	}

	public static List<Product> all() {
		return ITEMS;
	}

	public static Optional<Product> find(String id) {
		return ITEMS.stream().filter(p -> p.getId().equals(id)).findFirst();
	}

	public static long count(String chip) {
		return ITEMS.stream().filter(CHIPS.get(chip)).count();
	}

	public static String searchText(Product p) {
		return p.getName() + " " + p.getSku() + " " + p.getCategory() + " " + p.getSupplier();
	}

	public static Product add(Product p) {
		p.setId(String.valueOf(ITEMS.stream().mapToInt(x -> Integer.parseInt(x.getId())).max().orElse(1000) + 1));
		p.setSku("PRD-" + p.getId());
		ITEMS.add(0, p);
		return p;
	}

	private static Map<String, SerializablePredicate<Product>> chips(String... labels) {
		Map<String, SerializablePredicate<Product>> chips = new LinkedHashMap<>();
		for (String label : labels) {
			chips.put(label, "All".equals(label) ? p -> true : p -> label.equals(p.getStatus()));
		}
		return chips;
	}
}
