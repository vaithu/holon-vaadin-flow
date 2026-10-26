package com.iyensoft.vaadin.flow.io.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class ValueParsersTest {

	@Test
	void parsesNumbersIgnoringGroupingSeparators() throws Exception {
		assertThat(ValueParsers.forType(Integer.class).parse("1,234")).isEqualTo(1234);
		assertThat(ValueParsers.forType(Long.class).parse("1 234")).isEqualTo(1234L);
		assertThat(ValueParsers.forType(BigDecimal.class).parse("1,234.50")).isEqualByComparingTo("1234.50");
	}

	@Test
	void rejectsNonNumericValuesWithAUsefulMessage() {
		assertThatThrownBy(() -> ValueParsers.forType(Integer.class).parse("twelve"))
				.isInstanceOf(ValueParseException.class).hasMessageContaining("whole number");
	}

	@Test
	void parsesBooleansLeniently() throws Exception {
		final ValueParser<Boolean> parser = ValueParsers.forType(Boolean.class);
		assertThat(parser.parse("yes")).isTrue();
		assertThat(parser.parse("TRUE")).isTrue();
		assertThat(parser.parse("1")).isTrue();
		assertThat(parser.parse("n")).isFalse();
		assertThat(parser.parse("0")).isFalse();
	}

	@Test
	void parsesIsoDates() throws Exception {
		assertThat(ValueParsers.forType(LocalDate.class).parse("2024-03-07")).isEqualTo(LocalDate.of(2024, 3, 7));
	}

	@Test
	void rejectsNonIsoDates() {
		assertThatThrownBy(() -> ValueParsers.forType(LocalDate.class).parse("07/03/2024"))
				.isInstanceOf(ValueParseException.class).hasMessageContaining("not a valid date");
	}

	@Test
	void parsesEnumsCaseInsensitively() throws Exception {
		assertThat(ValueParsers.forType(Season.class).parse("summer")).isEqualTo(Season.SUMMER);
	}

	@Test
	void enumFormatHintListsTheAcceptedValues() {
		assertThat(ValueParsers.formatHint(Season.class)).contains("SUMMER").contains("WINTER");
	}

	@Test
	void dateFormatHintShowsThePattern() {
		assertThat(ValueParsers.formatHint(LocalDate.class)).contains("YYYY-MM-DD");
	}

	@Test
	void everySupportedTypeOffersAValidExample() throws Exception {
		assertThat(ValueParsers.forType(LocalDate.class).parse(ValueParsers.example(LocalDate.class))).isNotNull();
		assertThat(ValueParsers.forType(Integer.class).parse(ValueParsers.example(Integer.class))).isNotNull();
		assertThat(ValueParsers.forType(BigDecimal.class).parse(ValueParsers.example(BigDecimal.class))).isNotNull();
		assertThat(ValueParsers.forType(Boolean.class).parse(ValueParsers.example(Boolean.class))).isNotNull();
		assertThat(ValueParsers.forType(Season.class).parse(ValueParsers.example(Season.class)))
				.isEqualTo(Season.SPRING);
	}

	@Test
	void unsupportedTypesAskForAnExplicitParser() {
		assertThatThrownBy(() -> ValueParsers.forType(Object.class)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("parser");
	}

	enum Season {
		SPRING, SUMMER, AUTUMN, WINTER
	}

}
