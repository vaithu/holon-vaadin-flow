package com.holonplatform.vaadin.flow.navigator.test.routes;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.UUID;

import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.holonplatform.vaadin.flow.navigator.test.data.TestParameterType;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;

@SuppressWarnings("serial")
@Route("ft/types")
public class FeatureTypesView extends Div {

	@QueryParameter
	private UUID uuid;

	@QueryParameter
	private Instant at;

	@QueryParameter
	private ZonedDateTime zoned;

	@QueryParameter
	private OffsetDateTime offset;

	@QueryParameter
	private TestParameterType custom;

	public UUID getUuid() {
		return uuid;
	}

	public Instant getAt() {
		return at;
	}

	public ZonedDateTime getZoned() {
		return zoned;
	}

	public OffsetDateTime getOffset() {
		return offset;
	}

	public TestParameterType getCustom() {
		return custom;
	}

}
