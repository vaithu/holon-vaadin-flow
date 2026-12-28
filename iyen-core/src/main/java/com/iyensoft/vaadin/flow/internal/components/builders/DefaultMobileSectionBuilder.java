/*
 * Copyright 2016-2026 Axioma srl.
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
package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.builders.MobileSectionBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;

/**
 * Default {@link MobileSectionBuilder} implementation.
 *
 * @since 12.0.1
 */
public class DefaultMobileSectionBuilder implements MobileSectionBuilder {

    private final Div section = new Div();
    private final Div body = new Div();

    /**
     * Constructor.
     * @param title the section title, {@code null} for an untitled section
     */
    public DefaultMobileSectionBuilder(String title) {
        super();
        section.addClassName(CssClasses.CLASS_MD_SECTION);
        body.addClassName(CssClasses.CLASS_MD_SECTION_BODY);
        if (title != null) {
            H3 heading = new H3(title);
            heading.addClassName(CssClasses.CLASS_MD_SECTION_TITLE);
            section.add(heading);
        }
        section.add(body);
    }

    @Override
    public MobileSectionBuilder subtitle(String text) {
        Span subtitle = new Span(text);
        subtitle.addClassName(CssClasses.CLASS_MD_SECTION_SUBTITLE);
        section.addComponentAtIndex(0, subtitle);
        return this;
    }

    @Override
    public MobileSectionBuilder row(String label, String value) {
        return row(label, value, MobileDetail.Tone.NEUTRAL);
    }

    @Override
    public MobileSectionBuilder row(Localizable label, String value) {
        return row(MobileDetail.text(label), value, MobileDetail.Tone.NEUTRAL);
    }

    @Override
    public MobileSectionBuilder row(String label, String value, MobileDetail.Tone tone) {
        return row(label, new Span(value), tone);
    }

    @Override
    public MobileSectionBuilder row(String label, Component value, MobileDetail.Tone tone) {
        Span caption = new Span(label);
        caption.addClassName(CssClasses.CLASS_MD_ROW_LABEL);
        Div content = new Div(value);
        content.addClassNames(CssClasses.CLASS_MD_ROW_VALUE, MobileDetail.toneClass(tone));
        Div row = new Div(caption, content);
        row.addClassName(CssClasses.CLASS_MD_ROW);
        body.add(row);
        return this;
    }

    @Override
    public MobileSectionBuilder item(String title, String subtitle, String value, Component trailing) {
        Div text = new Div(new Span(title), new Span(subtitle));
        text.addClassName(CssClasses.CLASS_MD_ITEM_TEXT);
        Div end = new Div(new Span(value));
        end.addClassName(CssClasses.CLASS_MD_ITEM_END);
        if (trailing != null) {
            end.add(trailing);
        }
        Div row = new Div(text, end);
        row.addClassName(CssClasses.CLASS_MD_ITEM);
        body.add(row);
        return this;
    }

    @Override
    public MobileSectionBuilder add(Component... components) {
        for (Component component : components) {
            Div row = new Div(component);
            row.addClassName(CssClasses.CLASS_MD_FIELD_ROW);
            body.add(row);
        }
        return this;
    }

    @Override
    public Div build() {
        return section;
    }

}
