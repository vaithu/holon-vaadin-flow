package com.iyensoft.vaadin.flow.components;

/**
 * Where the create and edit forms of an entity open.
 *
 * @see EntityFormDefinition#resolve(EntityFormMode)
 * @since 12.0.1
 */
public enum EntityFormMode {

    /**
     * Decided by the number of input fields: a {@link EntityFormSheet sheet} when the form has fewer fields than
     * {@link EntityFormDefinition#sheetThreshold()}, otherwise a full page.
     */
    AUTO,

    /** Always a {@link EntityFormSheet sheet}, whatever the number of fields. */
    SHEET,

    /** Always a full page view. */
    PAGE
}
