package com.holonplatform.vaadin.flow.navigator.test.routes;

import java.util.List;

import com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;

@Route("rt/files/:path*")
public class RouteFilesView extends Div {

	@RouteParameter
	private List<String> path;

	public List<String> getPath() {
		return path;
	}

}
