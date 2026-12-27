package com.iyensoft.vaadin.flow.utils;

import com.holonplatform.vaadin.flow.components.CssClasses;

public class Font {

    private Font() {}

    public enum Size {
        XXSMALL(CssClasses.CLASS_FONT_SIZE_XXSMALL),
        XSMALL(CssClasses.CLASS_FONT_SIZE_XSMALL),
        SMALL(CssClasses.CLASS_FONT_SIZE_SMALL),
        MEDIUM(CssClasses.CLASS_FONT_SIZE_MEDIUM),
        LARGE(CssClasses.CLASS_FONT_SIZE_LARGE),
        XLARGE(CssClasses.CLASS_FONT_SIZE_XLARGE),
        XXLARGE(CssClasses.CLASS_FONT_SIZE_XXLARGE),
        XXXLARGE(CssClasses.CLASS_FONT_SIZE_XXXLARGE);

        private final String className;

        Size(String className) {
            this.className = className;
        }

        public String getClassName() {
            return this.className;
        }
    }

    public enum Weight {
        THIN(CssClasses.CLASS_FONT_WEIGHT_THIN),
        EXTRALIGHT(CssClasses.CLASS_FONT_WEIGHT_EXTRALIGHT),
        LIGHT(CssClasses.CLASS_FONT_WEIGHT_LIGHT),
        NORMAL(CssClasses.CLASS_FONT_WEIGHT_NORMAL),
        MEDIUM(CssClasses.CLASS_FONT_WEIGHT_MEDIUM),
        SEMIBOLD(CssClasses.CLASS_FONT_WEIGHT_SEMIBOLD),
        BOLD(CssClasses.CLASS_FONT_WEIGHT_BOLD),
        EXTRABOLD(CssClasses.CLASS_FONT_WEIGHT_EXTRABOLD),
        BLACK(CssClasses.CLASS_FONT_WEIGHT_BLACK);

        private final String className;

        Weight(String className) {
            this.className = className;
        }

        public String getClassName() {
            return this.className;
        }
    }

    public enum LineHeight {
        NONE(CssClasses.CLASS_LINE_HEIGHT_NONE),
        XSMALL(CssClasses.CLASS_LINE_HEIGHT_XSMALL),
        SMALL(CssClasses.CLASS_LINE_HEIGHT_SMALL),
        MEDIUM(CssClasses.CLASS_LINE_HEIGHT_MEDIUM);

        private final String className;

        LineHeight(String className) {
            this.className = className;
        }

        public String getClassName() {
            return this.className;
        }
    }

}