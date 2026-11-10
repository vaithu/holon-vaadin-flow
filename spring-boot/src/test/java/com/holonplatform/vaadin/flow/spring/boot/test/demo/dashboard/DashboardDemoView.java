package com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard.DashboardScenario.Tier;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.IFrame;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Dashboard demo launcher.
 *
 * <p>Media queries react to the <em>viewport</em>, so resizing a {@code div} cannot show how the
 * dashboard behaves on a phone. Each preview therefore loads the scenario route in an
 * {@link IFrame} of the device's real CSS width: the dashboard inside sees exactly the viewport it
 * would see on that device. "All sizes" renders every device side by side, scaled down.
 */
@Route("dashboard-demo")
@PageTitle("Dashboard demo")
@StyleSheet("context://dashboard-demo.css")
public class DashboardDemoView extends Div {

	/** Device presets: one per layout.css breakpoint tier. */
	public enum Device {

		PHONE("Phone", 390, 780),
		LARGE_PHONE("Large phone", 700, 900),
		TABLET("Tablet", 820, 1000),
		LAPTOP("Laptop", 1100, 800),
		DESKTOP("Desktop", 1366, 860),
		WIDE("Wide screen", 1600, 900);

		private final String label;
		private final int width;
		private final int height;

		Device(String label, int width, int height) {
			this.label = label;
			this.width = width;
			this.height = height;
		}

		public String getLabel() {
			return label;
		}

		public int getWidth() {
			return width;
		}

		public int getHeight() {
			return height;
		}
	}

	static final String ALL_SIZES = "All sizes";
	private static final double OVERVIEW_SCALE = 0.4;

	private final Select<DashboardScenario> scenarioSelect = new Select<>();
	private final RadioButtonGroup<String> sizeGroup = new RadioButtonGroup<>();
	private final Anchor openFullPage = new Anchor();
	private final Div preview = new Div();

	public DashboardDemoView() {
		addClassName("demo-page");

		H1 title = new H1("Dashboard demo");
		title.addClassName("demo-page__title");
		Paragraph intro = new Paragraph("Real-world dashboards built with Dashboard, DashboardSection and "
				+ "DashboardWidget on the RowBuilder / ColumnBuilder grid. Pick a scenario and a screen size: "
				+ "each preview is a real viewport of that width, so the responsive breakpoints apply exactly "
				+ "as they would on the device.");
		intro.addClassName("demo-page__description");

		scenarioSelect.setLabel("Scenario");
		scenarioSelect.setItems(DashboardScenario.values());
		scenarioSelect.setItemLabelGenerator(DashboardScenario::getTitle);
		scenarioSelect.setValue(DashboardScenario.SALES);

		sizeGroup.setLabel("Screen size");
		List<String> sizes = new ArrayList<>(Arrays.stream(Device.values()).map(Device::getLabel).toList());
		sizes.add(ALL_SIZES);
		sizeGroup.setItems(sizes);
		sizeGroup.setValue(Device.TABLET.getLabel());

		openFullPage.setText("Open full page");
		openFullPage.addClassName("demo-page__back");

		scenarioSelect.addValueChangeListener(e -> updatePreview());
		sizeGroup.addValueChangeListener(e -> updatePreview());

		Div controls = ResponsiveDiv.flex().row().wrap().alignCenter().gapL()
				.add(scenarioSelect, sizeGroup, openFullPage).build();
		controls.addClassName("demo-controls");

		preview.addClassName("demo-preview");

		add(title, intro, controls, preview, referenceMatrix());
		updatePreview();
	}

	private void updatePreview() {
		DashboardScenario scenario = scenarioSelect.getValue();
		String size = sizeGroup.getValue();
		openFullPage.setHref(scenario.getRoute());
		preview.removeAll();
		if (ALL_SIZES.equals(size)) {
			preview.addClassName("demo-preview--overview");
			Arrays.stream(Device.values()).forEach(d -> preview.add(frame(scenario, d, OVERVIEW_SCALE)));
		} else {
			preview.removeClassName("demo-preview--overview");
			Arrays.stream(Device.values()).filter(d -> d.getLabel().equals(size)).findFirst()
					.ifPresent(d -> preview.add(frame(scenario, d, 1)));
		}
	}

	static String expectation(DashboardScenario scenario, Device device) {
		Tier tier = Tier.forWidth(device.getWidth());
		int columns = scenario.getColumns(tier);
		return device.getLabel() + " \u00B7 " + device.getWidth() + " \u00D7 " + device.getHeight() + " \u00B7 "
				+ tier.getKey() + " \u00B7 expected " + columns + (columns == 1 ? " column" : " columns");
	}

	private static Div frame(DashboardScenario scenario, Device device, double scale) {
		IFrame iframe = new IFrame(scenario.getRoute());
		iframe.setTitle(scenario.getTitle() + " on " + device.getLabel());
		iframe.setWidth(device.getWidth() + "px");
		iframe.setHeight(device.getHeight() + "px");
		iframe.addClassName("demo-frame__iframe");

		Div viewport = new Div(iframe);
		viewport.addClassName("demo-frame__viewport");
		if (scale < 1) {
			iframe.getStyle().set("transform", "scale(" + scale + ")");
			viewport.setWidth(Math.round(device.getWidth() * scale) + "px");
			viewport.setHeight(Math.round(device.getHeight() * scale) + "px");
		}

		Span caption = new Span(expectation(scenario, device));
		caption.addClassName("demo-frame__caption");
		Div frame = new Div(caption, viewport);
		frame.addClassName("demo-frame");
		return frame;
	}

	/** Columns per breakpoint tier for every scenario. */
	private static Div referenceMatrix() {
		Element table = new Element("table");
		table.getClassList().add("demo-table");
		Element head = new Element("tr").appendChild(new Element("th").setText("Scenario"));
		for (Tier tier : Tier.values()) {
			head.appendChild(new Element("th").setText(tier.getKey() + " (" + tier.getLabel() + ")"));
		}
		table.appendChild(new Element("thead").appendChild(head));
		Element body = new Element("tbody");
		for (DashboardScenario scenario : DashboardScenario.values()) {
			Element tr = new Element("tr").appendChild(new Element("th").setText(scenario.getTitle()));
			for (Tier tier : Tier.values()) {
				tr.appendChild(new Element("td").setText(String.valueOf(scenario.getColumns(tier))));
			}
			body.appendChild(tr);
		}
		table.appendChild(body);

		Div wrapper = new Div();
		wrapper.addClassName("demo-table-wrapper");
		wrapper.getElement().appendChild(table);
		Div section = new Div(new H2("Columns per breakpoint"), wrapper);
		section.addClassName("demo-reference");
		return section;
	}
}
