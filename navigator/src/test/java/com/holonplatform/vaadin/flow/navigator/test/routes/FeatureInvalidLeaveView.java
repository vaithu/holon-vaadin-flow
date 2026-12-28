package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.holonplatform.vaadin.flow.navigator.annotations.OnLeave;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;

@SuppressWarnings("serial")
@Route("ft/invalid-leave")
public class FeatureInvalidLeaveView extends Div {

	@OnLeave
	public void onLeave(String value) {
	}

}
