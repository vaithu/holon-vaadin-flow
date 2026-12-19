package com.holonplatform.vaadin.flow.navigator.test.routes;

import com.holonplatform.vaadin.flow.navigator.annotations.OnLeave;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.Route;

@SuppressWarnings("serial")
@Route("ft/leave")
public class FeatureLeaveView extends Div {

	private int count;
	private boolean dirty;

	public void setDirty(boolean dirty) {
		this.dirty = dirty;
	}

	@OnLeave
	public void onLeave() {
		count++;
	}

	@OnLeave
	public void confirmLeave(BeforeLeaveEvent event) {
		count++;
		if (dirty) {
			event.postpone();
		}
	}

	public int getCount() {
		return count;
	}

}
