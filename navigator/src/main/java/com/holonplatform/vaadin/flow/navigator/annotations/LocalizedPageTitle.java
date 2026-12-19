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
package com.holonplatform.vaadin.flow.navigator.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.holonplatform.vaadin.flow.navigator.LocalizedPageTitleGenerator;

/**
 * Declares a localizable page title for a route target class, using a message code to obtain the title translation
 * from the current Holon <code>LocalizationContext</code> (or the Vaadin <code>I18NProvider</code>).
 * <p>
 * The localized title is resolved by the {@link LocalizedPageTitleGenerator}, which must be registered either as the
 * application-wide Vaadin <code>PageTitleGenerator</code> or for specific routes using the Vaadin
 * <code>@DynamicPageTitle</code> annotation. The navigation menus built using the
 * {@link com.holonplatform.vaadin.flow.navigator.NavigationMenu} API always use the localized title.
 * </p>
 *
 * @since 12.0.1
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
public @interface LocalizedPageTitle {

	/**
	 * The default page title, used when no translation is available for the {@link #messageCode()}. If empty, the
	 * Vaadin <code>@PageTitle</code> value, if any, is used as default title.
	 * @return The default page title
	 */
	String value() default "";

	/**
	 * The page title localization message code.
	 * @return The page title message code
	 */
	String messageCode();

}
