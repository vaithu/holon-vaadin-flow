package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.holonplatform.vaadin.flow.navigator.test.data.AuthLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import jakarta.annotation.security.RolesAllowed;

@SuppressWarnings("serial")
@AnonymousAllowed
@RolesAllowed("admin")
@Route(value = "ft/anonymous", layout = AuthLayout.class)
public class FeatureAnonymousView extends Div {

}
