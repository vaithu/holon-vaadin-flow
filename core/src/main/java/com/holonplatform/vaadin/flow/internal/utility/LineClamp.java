package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum LineClamp {
        LINE_CLAMP_1(CssClasses.CLASS_LINE_CLAMP_1),
        LINE_CLAMP_2(CssClasses.CLASS_LINE_CLAMP_2),
        LINE_CLAMP_3(CssClasses.CLASS_LINE_CLAMP_3),
        LINE_CLAMP_4(CssClasses.CLASS_LINE_CLAMP_4);

        private final String className;

        LineClamp(String className) {
            this.className = className;
        }

        public String getClassName() {
            return this.className;
        }
    }