package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.property.StringProperty;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.provider.QuerySortOrder;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.renderer.LitRenderer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultListingBundleBuilderTest {

	@Test
	void listingBundle_fillsAvailableHeightThroughItsStylesheet() {
		ListingBundle<Person> bundle = Components.listing(Person.class).build();

		assertThat(bundle.hasClassName(CssClasses.CLASS_LISTING_BUNDLE)).isTrue();
	}

	@Test
	void styleNamesAreAppliedToTheListingBundle() {
		var bundle = Components.listing(Person.class)
				.styleName("listing-bundle--dense")
				.styleNames("listing-custom-a", "listing-custom-b")
				.styleName("listing-custom-c listing-custom-d")
				.build();

		assertThat(bundle.hasClassName("listing-bundle--dense")).isTrue();
		assertThat(bundle.hasClassName("listing-custom-a")).isTrue();
		assertThat(bundle.hasClassName("listing-custom-b")).isTrue();
		assertThat(bundle.hasClassName("listing-custom-c")).isTrue();
		assertThat(bundle.hasClassName("listing-custom-d")).isTrue();
	}

	@Test
	void autoWidth_configuresColumnsByKey() {
		var bundle = Components.listing(Person.class).columns("firstName", "lastName").build();
		var firstName = bundle.grid().getColumnByKey("firstName");
		var lastName = bundle.grid().getColumnByKey("lastName");

		assertThat(bundle.autoWidth("firstName")).isSameAs(bundle);
		assertThat(firstName.isAutoWidth()).isTrue();
		assertThat(bundle.autoWidth("lastName", false)).isSameAs(bundle);
		assertThat(lastName.isAutoWidth()).isFalse();
		assertThat(bundle.columnsAutoWidth()).isSameAs(bundle);
		assertThat(firstName.isAutoWidth()).isTrue();
		assertThat(lastName.isAutoWidth()).isTrue();
		assertThatThrownBy(() -> bundle.autoWidth("unknown"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Unknown listing column: unknown");
	}

	@Test
	void propertyDefinitionsDriveDefaultColumnWidths() {
		var bundle = Components.listing(SizedPerson.class)
				.columns("code", "name", "notes", "unbounded")
				.build();

		assertThat(bundle.grid().getColumnByKey("code").getWidth())
				.isEqualTo("clamp(6rem, calc(8ch + 2rem), 30rem)");
		assertThat(bundle.grid().getColumnByKey("name").getWidth())
				.isEqualTo("clamp(6rem, calc(40ch + 2rem), 30rem)");
		assertThat(bundle.grid().getColumnByKey("notes").getWidth())
				.isEqualTo("clamp(6rem, calc(500ch + 2rem), 30rem)");
		assertThat(bundle.grid().getColumnByKey("code").isAutoWidth()).isFalse();
		assertThat(bundle.grid().getColumnByKey("unbounded").isAutoWidth()).isTrue();
		assertThat(bundle.grid().getColumnByKey("code").getFlexGrow()).isZero();

		var overridden = Components.listing(SizedPerson.class)
				.columns("code")
				.withListingPostProcessor(listing ->
						listing.getGrid().getColumnByKey("code").setWidth("123px"))
				.build();
		assertThat(overridden.grid().getColumnByKey("code").getWidth()).isEqualTo("123px");
	}

	/**
	 * When autoCreateColumns=false, columns() is a query-projection hint only.
	 * No grid columns are created even if explicit column names are provided.
	 */
	@Test
	void autoCreateColumnsFalse_withExplicitColumns_gridHasNoColumns() {
		ListingBundle<Person> bundle = Components.listing(Person.class)
				.autoCreateColumns(false)
				.columns("lastName", "firstName")
				.build();

		assertThat(bundle.listing().getVisibleColumns()).isEmpty();
		assertThat(bundle.grid().getColumns()).isEmpty();
	}

	/**
	 * When autoCreateColumns=false and no explicit columns provided,
	 * the grid has no columns.
	 */
	@Test
	void autoCreateColumnsFalse_withoutExplicitColumnsCreatesNoGridColumns() {
		ListingBundle<Person> bundle = Components.listing(Person.class)
				.autoCreateColumns(false)
				.build();

		assertThat(bundle.listing().getVisibleColumns()).isEmpty();
		assertThat(bundle.grid().getColumns()).isEmpty();
	}

	/**
	 * When autoCreateColumns=true and explicit columns are provided,
	 * the grid shows only those columns in the specified order.
	 */
	@Test
	void autoCreateColumnsTrue_withExplicitColumns_gridShowsOnlyThoseColumns() {
		ListingBundle<Person> bundle = Components.listing(Person.class)
				.autoCreateColumns(true)
				.columns("firstName")
				.build();

		assertThat(bundle.listing().getVisibleColumns()).extracting(Object::toString).containsExactly("firstName");
		assertThat(bundle.grid().getColumns())
				.extracting(Grid.Column::getKey)
				.containsExactly("firstName");
	}

	/**
	 * When autoCreateColumns=true and multiple explicit columns are provided,
	 * the grid shows exactly those columns in the specified order.
	 */
	@Test
	void autoCreateColumnsTrue_withMultipleExplicitColumns_gridShowsColumnsInOrder() {
		ListingBundle<Person> bundle = Components.listing(Person.class)
				.autoCreateColumns(true)
				.columns("firstName", "lastName")
				.build();

		List<String> gridKeys = bundle.grid().getColumns().stream()
				.map(Grid.Column::getKey)
				.toList();

		assertThat(gridKeys).containsExactly("firstName", "lastName");
		assertThat(bundle.listing().getVisibleColumns()).extracting(Object::toString).containsExactly("firstName", "lastName");
	}

	@Test
	void matrixView_forwardsCustomRendererTextAndHeading() {
		Person person = new Person();
		person.setFirstName("Ada");
		var bundle = Components.listing(Person.class)
				.columns("firstName")
				.matrixView(1)
				.matrixHeading(Person::getFirstName)
				.matrixValue("firstName", Person::getFirstName)
				.withListingPostProcessor(listing -> listing.getGrid().getColumnByKey("firstName")
						.setRenderer(LitRenderer.<Person>of("${item.firstName}")
								.withProperty("firstName", Person::getFirstName)))
				.fetch((query, text, sort) -> Stream.of(person))
				.build();

		var matrix = bundle.listing().getMatrixView().orElseThrow();
		matrix.setActive(true);

		assertThat(matrix.getTable().getHeaderRows().getFirst().getHeaderCells())
				.extracting(cell -> cell.getText()).containsExactly("Field", "Ada");
		assertThat(matrix.getTable().getBodyRows().getFirst().getDataCells().getFirst().getText()).isEqualTo("Ada");
	}

	/**
	 * When autoCreateColumns=true, explicit columns combined with hidden()
	 * result in all columns present in the grid, with hidden ones excluded from
	 * visibleColumns and included in hiddenColumns.
	 */
	@Test
	void autoCreateColumnsTrue_withHiddenColumn_visibleColumnsExcludesHidden() {
		ListingBundle<Person> bundle = new DefaultListingBundleBuilder<>(Person.class)
				.autoCreateColumns(true)
				.columns("firstName", "lastName")
				.hidden("lastName")
				.build();

		assertThat(bundle.grid().getColumns())
				.extracting(Grid.Column::getKey)
				.containsExactly("firstName", "lastName");
		assertThat(bundle.listing().getVisibleColumns()).extracting(Object::toString).containsExactly("firstName");
		assertThat(bundle.listing().getHiddenColumns()).extracting(Object::toString).containsExactly("lastName");
	}

	@Test
	void managedFetch_updatesListingOwnedQueryContext() {
		QuerySortOrder sort = new QuerySortOrder("lastName", SortDirection.DESCENDING);
		ListingBundle<Person> bundle = Components.listing(Person.class)
				.fetch((query, text, querySort) -> Stream.empty())
				.build();

		bundle.listing().getDataProvider()
				.fetch(new Query<>(0, 10, List.of(sort), null, null))
				.close();

		assertThat(bundle.queryContext().searchText()).isEmpty();
		assertThat(bundle.queryContext().getQueryFilter()).isNull();
		assertThat(bundle.queryContext().getQuerySort()).isNotNull();
	}

	@Test
	void semanticRows_generatePartsAndRejectNullVariants() {
		for (var variant : ListingBundle.RowVariant.values()) {
			var bundle = Components.listing(Person.class).rowVariants(person -> variant).build();
			String expected = variant == ListingBundle.RowVariant.STANDARD ? ""
					: "listing-" + variant.name().toLowerCase(java.util.Locale.ROOT);
			assertThat(bundle.grid().getPartNameGenerator().apply(new Person())).isEqualTo(expected);
		}
		var invalid = Components.listing(Person.class).rowVariants(person -> null).build();
		assertThatThrownBy(() -> invalid.grid().getPartNameGenerator().apply(new Person()))
				.isInstanceOf(NullPointerException.class).hasMessage("row variant must not be null");
	}

	@Test
	void summaryFooter_refreshesWithoutFetchingRowsOrAppendingFooters() {
		var summaryReads = new AtomicInteger();
		var fetches = new AtomicInteger();
		var bundle = Components.listing(Person.class)
				.columns("firstName", "lastName")
				.fetch((query, text, sort) -> {
					fetches.incrementAndGet();
					return Stream.empty();
				})
				.summaryFooter(() -> summaryReads.incrementAndGet() == 1
						? Map.of("firstName", "Total", "lastName", "42")
						: Map.of("lastName", "43"))
				.build();
		var footer = bundle.grid().getFooterRows().getFirst();
		assertThat(footer.getCell(bundle.grid().getColumnByKey("firstName")).getText()).isEqualTo("Total");
		assertThat(footer.getCell(bundle.grid().getColumnByKey("lastName")).getText()).isEqualTo("42");

		bundle.refreshSummaryFooter();

		assertThat(bundle.grid().getFooterRows()).hasSize(1);
		assertThat(footer.getCell(bundle.grid().getColumnByKey("firstName")).getText()).isEmpty();
		assertThat(footer.getCell(bundle.grid().getColumnByKey("lastName")).getText()).isEqualTo("43");
		assertThat(summaryReads).hasValue(2);
		assertThat(fetches).hasValue(0);
	}

	@Test
	void summaryFooter_rejectsInvalidDataAndKeepsPreviousValues() {
		var bundle = Components.listing(Person.class).columns("firstName")
				.summaryFooter(() -> Map.of("firstName", "Total")).build();
		assertThatThrownBy(() -> bundle.summaryFooter(() -> Map.of("unknown", "Invalid")))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("unknown");
		assertThat(bundle.grid().getFooterRows().getFirst()
				.getCell(bundle.grid().getColumnByKey("firstName")).getText()).isEqualTo("Total");
		assertThatThrownBy(() -> bundle.summaryFooter(() -> null)).isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> bundle.summaryFooter(() -> {
			var values = new java.util.HashMap<String, String>();
			values.put("firstName", null);
			return values;
		})).isInstanceOf(NullPointerException.class);
	}

	@Test
	void ordinaryListings_doNotAcquireSummaryFooters() {
		var bundle = Components.listing(Person.class).build();
		bundle.refreshSummaryFooter();
		assertThat(bundle.grid().getFooterRows()).isEmpty();
	}

	@Test
	void semanticAccents_useBrandTokensAndCanBeReset() {
		var bundle = Components.listing(Person.class)
				.rowAccent(ListingBundle.RowVariant.SECTION, AccentColor.INFO)
				.rowAccent(ListingBundle.RowVariant.SUBTOTAL, AccentColor.WARNING)
				.rowAccent(ListingBundle.RowVariant.TOTAL, AccentColor.ERROR)
				.summaryFooterAccent(AccentColor.SUCCESS).build();
		assertThat(bundle.grid().getStyle().get("--listing-section-color"))
				.isEqualTo("color-mix(in srgb, var(--brand-text) 85%, var(--text-primary))");
		assertThat(bundle.grid().getStyle().get("--listing-subtotal-color"))
				.isEqualTo("color-mix(in srgb, var(--warn-text) 85%, var(--text-primary))");
		assertThat(bundle.grid().getStyle().get("--listing-total-color"))
				.isEqualTo("color-mix(in srgb, var(--err-text) 85%, var(--text-primary))");
		assertThat(bundle.grid().getStyle().get("--listing-summary-color"))
				.isEqualTo("color-mix(in srgb, var(--ok-dark) 85%, var(--text-primary))");
		bundle.rowAccent(ListingBundle.RowVariant.SECTION, null).summaryFooterAccent(null);
		assertThat(bundle.grid().getStyle().get("--listing-section-color")).isNull();
		assertThat(bundle.grid().getStyle().get("--listing-summary-color")).isNull();
		assertThatThrownBy(() -> bundle.rowAccent(ListingBundle.RowVariant.STANDARD, AccentColor.INFO))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> bundle.summaryFooterAccent(AccentColor.PURPLE))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void propertyListings_supportSemanticRowsAndSummaryFooters() {
		var name = StringProperty.create("name");
		var bundle = Components.listing(name)
				.rowVariants(row -> ListingBundle.RowVariant.SUBTOTAL)
				.rowAccent(ListingBundle.RowVariant.SUBTOTAL, AccentColor.INFO)
				.summaryFooterAccent(AccentColor.SUCCESS)
				.summaryFooter(() -> Map.of("name", "All records"))
				.build();
		assertThat(bundle.grid().getPartNameGenerator().apply(
				com.holonplatform.core.property.PropertyBox.builder(name).set(name, "A").build()))
				.isEqualTo("listing-subtotal");
		assertThat(bundle.grid().getFooterRows().getFirst()
				.getCell(bundle.grid().getColumnByKey("name")).getText()).isEqualTo("All records");
		assertThat(bundle.grid().getStyle().get("--listing-subtotal-color"))
				.isEqualTo("color-mix(in srgb, var(--brand-text) 85%, var(--text-primary))");
		assertThat(bundle.grid().getStyle().get("--listing-summary-color"))
				.isEqualTo("color-mix(in srgb, var(--ok-dark) 85%, var(--text-primary))");
		bundle.refreshSummaryFooter();
		assertThat(bundle.grid().getFooterRows()).hasSize(1);
	}

	@Test
	void summaryFooter_leavesUnkeyedColumnsBlank() {
		var bundle = Components.listing(Person.class).columns("firstName")
				.withListingPostProcessor(listing -> listing.getGrid().addColumn(Person::getLastName))
				.summaryFooter(() -> Map.of("firstName", "Total")).build();
		assertThat(bundle.grid().getFooterRows().getFirst()
				.getCell(bundle.grid().getColumns().getLast()).getText()).isEmpty();
	}

	static class Person {
		private String firstName;
		private String lastName;

		public String getFirstName() {
			return firstName;
		}

		public void setFirstName(String firstName) {
			this.firstName = firstName;
		}

		public String getLastName() {
			return lastName;
		}

		public void setLastName(String lastName) {
			this.lastName = lastName;
		}
	}

	static class SizedPerson {
		@Column(length = 8)
		private String code;
		@Column(length = 40)
		private String name;
		@Column(length = 500)
		private String notes;
		private String unbounded;

		public String getCode() {
			return code;
		}

		public String getName() {
			return name;
		}

		public String getNotes() {
			return notes;
		}

		public String getUnbounded() {
			return unbounded;
		}
	}
}
