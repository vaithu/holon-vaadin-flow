package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;

@Route("rt/default/:code?")
public class RouteDefaultView extends Div {

	@RouteParameter(defaultValue = "none")
	private String code;

	public String getCode() {
		return code;
	}

}
