package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.Route;

@Route("rt/legacy")
public class RouteUrlParameterView extends Div implements HasUrlParameter<String> {

	@Override
	public void setParameter(BeforeEvent event, String parameter) {
	}

}
