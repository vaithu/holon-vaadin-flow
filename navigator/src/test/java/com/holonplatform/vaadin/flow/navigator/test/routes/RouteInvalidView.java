package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;

@Route("rt/invalid/:id")
public class RouteInvalidView extends Div {

	@RouteParameter("missing")
	private String id;

}
