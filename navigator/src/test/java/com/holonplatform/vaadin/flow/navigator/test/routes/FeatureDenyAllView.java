package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import jakarta.annotation.security.DenyAll;

@SuppressWarnings("serial")
@DenyAll
@AnonymousAllowed
@Route("ft/deny")
public class FeatureDenyAllView extends Div {

}
