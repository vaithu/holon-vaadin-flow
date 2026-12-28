package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;

@Route("rt/text/:value")
public class RouteTextView extends Div {

	@RouteParameter
	private String value;

	public String getValue() {
		return value;
	}

}
