package com.holonplatform.vaadin.flow.components.utils;

import com.holonplatform.vaadin.flow.components.CssClasses;

public class Color {

    private Color() {}

    public enum Background {
        BASE(CssClasses.CLASS_COLOR_BG_BASE),
        TRANSPARENT(CssClasses.CLASS_COLOR_BG_TRANSPARENT),
        CONTRAST(CssClasses.CLASS_COLOR_BG_CONTRAST),
        CONTRAST_90(CssClasses.CLASS_COLOR_BG_CONTRAST_90),
        CONTRAST_80(CssClasses.CLASS_COLOR_BG_CONTRAST_80),
        CONTRAST_70(CssClasses.CLASS_COLOR_BG_CONTRAST_70),
        CONTRAST_60(CssClasses.CLASS_COLOR_BG_CONTRAST_60),
        CONTRAST_50(CssClasses.CLASS_COLOR_BG_CONTRAST_50),
        CONTRAST_40(CssClasses.CLASS_COLOR_BG_CONTRAST_40),
        CONTRAST_30(CssClasses.CLASS_COLOR_BG_CONTRAST_30),
        CONTRAST_20(CssClasses.CLASS_COLOR_BG_CONTRAST_20),
        CONTRAST_10(CssClasses.CLASS_COLOR_BG_CONTRAST_10),
        CONTRAST_5(CssClasses.CLASS_COLOR_BG_CONTRAST_5),
        PRIMARY(CssClasses.CLASS_COLOR_BG_PRIMARY),
        PRIMARY_50(CssClasses.CLASS_COLOR_BG_PRIMARY_50),
        PRIMARY_10(CssClasses.CLASS_COLOR_BG_PRIMARY_10),
        ERROR(CssClasses.CLASS_COLOR_BG_ERROR),
        ERROR_50(CssClasses.CLASS_COLOR_BG_ERROR_50),
        ERROR_10(CssClasses.CLASS_COLOR_BG_ERROR_10),
        SUCCESS(CssClasses.CLASS_COLOR_BG_SUCCESS),
        SUCCESS_50(CssClasses.CLASS_COLOR_BG_SUCCESS_50),
        SUCCESS_10(CssClasses.CLASS_COLOR_BG_SUCCESS_10);

        private final String className;

        Background(String className) {
            this.className = className;
        }

        public String getClassName() {
            return this.className;
        }
    }

    public enum Text {
        HEADER(CssClasses.CLASS_COLOR_TEXT_HEADER),
        BODY(CssClasses.CLASS_COLOR_TEXT_BODY),
        SECONDARY(CssClasses.CLASS_COLOR_TEXT_SECONDARY),
        TERTIARY(CssClasses.CLASS_COLOR_TEXT_TERTIARY),
        DISABLED(CssClasses.CLASS_COLOR_TEXT_DISABLED),
        PRIMARY(CssClasses.CLASS_COLOR_TEXT_PRIMARY),
        PRIMARY_CONTRAST(CssClasses.CLASS_COLOR_TEXT_PRIMARY_CONTRAST),
        ERROR(CssClasses.CLASS_COLOR_TEXT_ERROR),
        ERROR_CONTRAST(CssClasses.CLASS_COLOR_TEXT_ERROR_CONTRAST),
        SUCCESS(CssClasses.CLASS_COLOR_TEXT_SUCCESS),
        SUCCESS_CONTRAST(CssClasses.CLASS_COLOR_TEXT_SUCCESS_CONTRAST);

        private final String className;

        Text(String className) {
            this.className = className;
        }

        public String getClassName() {
            return this.className;
        }
    }

}