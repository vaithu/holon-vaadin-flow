package com.iyensoft.loadtest.controlplane.ui;

import com.vaadin.flow.component.login.LoginForm;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.JustifyContent;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route(value = "login", autoLayout = false)
@PageTitle("Sign in | Load-test control plane")
@AnonymousAllowed
public class LoginView extends Layout implements BeforeEnterObserver {

	private final LoginForm login = new LoginForm();

	public LoginView() {
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		addClassName(CssClasses.CLASS_PADDING_MEDIUM);
		setSizeFull();
		setAlignItems(AlignItems.CENTER);
		setJustifyContent(JustifyContent.CENTER);
		login.setAction("login");
		login.setForgotPasswordButtonVisible(false);
		add(login);
	}

	@Override
	public void beforeEnter(BeforeEnterEvent event) {
		login.setError(event.getLocation().getQueryParameters().getParameters().containsKey("error"));
	}
}
