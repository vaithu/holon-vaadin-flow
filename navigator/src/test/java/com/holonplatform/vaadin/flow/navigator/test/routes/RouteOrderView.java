package com.holonplatform.vaadin.flow.navigator.test.routes;

import java.util.Optional;

import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;

@Route("rt/order/:orderId/:tab?")
public class RouteOrderView extends Div {

	@RouteParameter
	private Long orderId;

	@RouteParameter
	private Optional<String> tab;

	@QueryParameter
	private String q;

	public Long getOrderId() {
		return orderId;
	}

	public Optional<String> getTab() {
		return tab;
	}

	public String getQ() {
		return q;
	}

}
