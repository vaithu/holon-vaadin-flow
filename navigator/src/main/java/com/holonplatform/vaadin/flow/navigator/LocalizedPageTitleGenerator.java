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
package com.holonplatform.vaadin.flow.navigator;

import java.io.Serial;

import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.holonplatform.vaadin.flow.navigator.annotations.LocalizedPageTitle;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.PageTitleContext;
import com.vaadin.flow.router.PageTitleGenerator;

/**
 * A Vaadin {@link PageTitleGenerator} which localizes the route page titles using the Holon localization support.
 * <p>
 * The title is resolved as follows:
 * <ul>
 * <li>If the route target class is annotated with {@link LocalizedPageTitle}, its message code is used to obtain the
 * localized title, using the annotation value or the {@link PageTitle} value as default title.</li>
 * <li>Otherwise, when the <em>page title as message code</em> mode is enabled (the default), the {@link PageTitle}
 * value is used as message code, falling back to the value itself if no translation is available.</li>
 * </ul>
 * <p>
 * Since the Vaadin page title resolution is used also by the Vaadin <code>Breadcrumbs</code> component in router mode,
 * registering this generator localizes the breadcrumbs titles too. It can be registered:
 * <ul>
 * <li>As the application-wide default generator, for example declaring it as a Spring bean (the Vaadin Spring
 * <code>Instantiator</code> uses the <code>PageTitleGenerator</code> type bean, if available) or through a custom
 * Vaadin <code>Instantiator</code>.</li>
 * <li>For specific routes, using the <code>@DynamicPageTitle(LocalizedPageTitleGenerator.class)</code>
 * annotation.</li>
 * </ul>
 *
 * @since 12.0.1
 */
public class LocalizedPageTitleGenerator implements PageTitleGenerator {

	@Serial
	private static final long serialVersionUID = -2611838906213366702L;

	private final boolean pageTitleAsMessageCode;

	/**
	 * Default constructor, with the <em>page title as message code</em> mode enabled.
	 */
	public LocalizedPageTitleGenerator() {
		this(true);
	}

	/**
	 * Constructor.
	 * @param pageTitleAsMessageCode Whether to use the {@link PageTitle} value as message code when the
	 *        {@link LocalizedPageTitle} annotation is not available
	 */
	public LocalizedPageTitleGenerator(boolean pageTitleAsMessageCode) {
		super();
		this.pageTitleAsMessageCode = pageTitleAsMessageCode;
	}

	/*
	 * (non-Javadoc)
	 * @see com.vaadin.flow.router.PageTitleGenerator#generatePageTitle(com.vaadin.flow.router.PageTitleContext)
	 */
	@Override
	public String generatePageTitle(PageTitleContext context) {
		return getLocalizedTitle(context.navigationTarget(), context.value(), pageTitleAsMessageCode);
	}

	/**
	 * Get the localized title of given route target class.
	 * @param navigationTarget The route target class (not null)
	 * @param defaultTitle The default title, i.e. the {@link PageTitle} value (may be null)
	 * @param pageTitleAsMessageCode Whether to use the default title as message code when the
	 *        {@link LocalizedPageTitle} annotation is not available
	 * @return The localized title, an empty String if not available
	 */
	public static String getLocalizedTitle(Class<? extends Component> navigationTarget, String defaultTitle,
			boolean pageTitleAsMessageCode) {
		final String title = (defaultTitle != null) ? defaultTitle : "";
		final LocalizedPageTitle localized = (navigationTarget != null)
				? navigationTarget.getAnnotation(LocalizedPageTitle.class)
				: null;
		if (localized != null) {
			final String fallback = localized.value().isEmpty() ? title : localized.value();
			return localize(fallback, localized.messageCode());
		}
		if (pageTitleAsMessageCode && !title.isBlank()) {
			return localize(title, title);
		}
		return title;
	}

	private static String localize(String defaultTitle, String messageCode) {
		if (messageCode == null || messageCode.isBlank()) {
			return defaultTitle;
		}
		try {
			final String localized = LocalizationProvider.localize(defaultTitle, messageCode);
			return (localized != null) ? localized : defaultTitle;
		} catch (RuntimeException e) {
			// no localization support available
			return defaultTitle;
		}
	}

}
