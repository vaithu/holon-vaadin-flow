package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.holonplatform.vaadin.flow.navigator.test.data.AuthLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;

@SuppressWarnings("serial")
@Route(value = "ft/auth", layout = AuthLayout.class)
public class FeatureAuthView extends Div {

}
