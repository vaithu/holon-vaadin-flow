/*
 * Copyright 2016-2018 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.holonplatform.vaadin.flow.navigator.internal.listeners;

import java.io.Serial;
import java.lang.reflect.Method;
import java.util.List;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.DialogBuilder;
import com.holonplatform.vaadin.flow.navigator.annotations.OnLeave;
import com.holonplatform.vaadin.flow.navigator.internal.UnsavedChangesSupport;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.BeforeLeaveEvent.ContinueNavigationAction;
import com.vaadin.flow.router.BeforeLeaveListener;
import com.vaadin.flow.router.ListenerPriority;
import com.vaadin.flow.server.VaadinService;

/**
 * A {@link BeforeLeaveListener} to fire the {@link OnLeave} annotated methods of the navigation target which is being
 * left.
 *
 * @since 12.0.1
 */
@ListenerPriority(Integer.MAX_VALUE)
public class DefaultNavigationTargetBeforeLeaveListener extends AbstractNavigationTargetListener
		implements BeforeLeaveListener {

	@Serial
	private static final long serialVersionUID = -2581722498624418717L;

	/*
	 * (non-Javadoc)
	 * @see com.vaadin.flow.router.internal.BeforeLeaveHandler#beforeLeave(com.vaadin.flow.router.BeforeLeaveEvent)
	 */
	@Override
	public void beforeLeave(BeforeLeaveEvent event) {
		final List<HasElement> activeChain = event.getUI().getInternals().getActiveRouterTargetsChain();
		if (activeChain == null || activeChain.isEmpty()) {
			return;
		}
		final HasElement navigationTarget = activeChain.get(0);
		if (navigationTarget == null) {
			return;
		}
		final NavigationTargetConfiguration configuration = getNavigationTargetConfigurationRegistry()
				.getConfiguration(navigationTarget.getClass(), VaadinService.getCurrent().getContext());
		for (Method method : configuration.getOnLeaveMethods()) {
			if (event.isPostponed()) {
				return;
			}
			LOGGER.debug(() -> "Invoke OnLeave method [" + method.getName() + "] for navigation target ["
					+ navigationTarget.getClass().getName() + "]");
			invokeMethod(navigationTarget, method, event);
		}
		if (!event.isPostponed()) {
			configuration.getConfirmLeaveMessage().ifPresent(message -> {
				if (UnsavedChangesSupport.hasUnsavedChanges(configuration, navigationTarget)) {
					LOGGER.debug(() -> "Unsaved changes detected for navigation target ["
							+ navigationTarget.getClass().getName() + "]: postpone navigation");
					confirmLeave(event.postpone(), message);
				}
			});
		}
	}

	/**
	 * Ask the user to confirm the navigation when there are unsaved changes.
	 * @param action The postponed navigation action
	 * @param message The confirmation message
	 */
	protected void confirmLeave(ContinueNavigationAction action, Localizable message) {
		DialogBuilder.question(confirm -> {
			if (confirm) {
				action.proceed();
			} else {
				action.cancel();
			}
		}).text(message).open();
	}

}
