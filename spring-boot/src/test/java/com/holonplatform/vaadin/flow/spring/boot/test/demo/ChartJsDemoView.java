package com.holonplatform.vaadin.flow.spring.boot.test.demo;

import java.io.Serial;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJsComponent;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.vaadin.flow.router.Route;

/**
 * Manual verification view for ChartJs host element rendering and options propagation.
 */
//@Uses(ChartJsComponent.class)
@Route("chartjs-demo")
public class ChartJsDemoView extends Layout {

	@Serial
	private static final long serialVersionUID = 5634082114263453572L;

	public ChartJsDemoView() {
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(CssClasses.CLASS_PADDING_MEDIUM);
		addClassName(CssClasses.CLASS_UI_WIDTH_FULL);

		ChartJsComponent chart = ChartJs.builder()
				.type(ChartType.BAR)
				.title("This is title")
				.subtitle("This is subtitle")
				.categories("Jan", "Feb", "Mar")
				.addSeries("Revenue", 12, 19, 3)
				.width("600px")
				.height("600px")
				.build();

//		Div container = new Div(chart);
//		container.addClassName("chartjs-demo-container");
		add(chart);
	}
}
