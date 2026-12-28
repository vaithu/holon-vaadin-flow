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

import com.vaadin.flow.router.BeforeLeaveEvent;

/**
 * Annotation which can be used on class methods when the class is a navigation (routing) target: the
 * <code>OnLeave</code> annotated methods will be invoked just before the navigation away from this class, i.e. before
 * the navigation target is detached from the UI.
 * <p>
 * The <code>OnLeave</code> annotated methods must be <code>public</code> and provide either no parameters or a single
 * parameter of type {@link BeforeLeaveEvent}, to obtain the event which triggered the method invocation.
 * </p>
 * <p>
 * The {@link BeforeLeaveEvent} can be used to implement a <em>leave guard</em>, for example to ask the user to confirm
 * leaving a view with unsaved changes: calling {@link BeforeLeaveEvent#postpone()} suspends the navigation, which can
 * be later resumed using the returned {@link BeforeLeaveEvent.ContinueNavigationAction}. When the navigation is
 * postponed, any other <code>OnLeave</code> annotated method of the same navigation target is not invoked.
 * </p>
 * <p>
 * When more than one <code>OnLeave</code> annotated method is present in the navigation target class, no specific
 * invocation order is guaranteed.
 * </p>
 * 
 * @since 12.0.1
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@Inherited
@Documented
public @interface OnLeave {

}
