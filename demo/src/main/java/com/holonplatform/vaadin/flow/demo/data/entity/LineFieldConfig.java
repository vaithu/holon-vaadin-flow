package com.holonplatform.vaadin.flow.demo.data.entity;

import com.holonplatform.core.beans.Identifier;
import com.iyensoft.vaadin.flow.lines.LineContext;
import com.iyensoft.vaadin.flow.lines.LineField;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One configured line column. A new column for a country or document type is a new row here, not new code; the same
 * key may appear in several rows with different conditions, e.g. the tax rate labelled "GST %" in India and "VAT %" in
 * Germany.
 */
@Entity(name = "linefield")
@Table(name = "line_field")
public class LineFieldConfig {

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "field_key", nullable = false, length = 40)
    private String fieldKey;

    @Column(name = "label", nullable = false, length = 60)
    private String label;

    /** {@code INPUT} or {@code COMPUTED}. */
    @Column(name = "kind", nullable = false, length = 10)
    private String kind;

    /** A {@link LineField.Type} name. */
    @Column(name = "field_type", nullable = false, length = 10)
    private String type;

    /** Where the column applies, e.g. {@code country=IN; docType=INVOICE}; empty for everywhere. */
    @Column(name = "conditions", length = 200)
    private String conditions;

    @Column(name = "position", nullable = false)
    private Integer position;

    @Column(name = "width", length = 20)
    private String width;

    @Column(name = "detail", nullable = false)
    private boolean detail;

    @Column(name = "required", nullable = false)
    private boolean required;

    /** Permissions that may see the column, separated by commas; empty for everyone. */
    @Column(name = "visible_to", length = 200)
    private String visibleTo;

    /** Permissions that may change the value, separated by commas; empty for everyone who sees it. */
    @Column(name = "editable_by", length = 200)
    private String editableBy;
    /** @return the engine's view of this row */
    public LineField toField() {
        LineField field = new LineField(fieldKey, label, LineField.Kind.valueOf(kind), LineField.Type.valueOf(type),
                LineContext.conditions(conditions), position == null ? 0 : position, width, false, false,
                LineField.permissions(visibleTo), LineField.permissions(editableBy));
        if (detail) {
            field = field.asDetail();
        }
        return required ? field.asRequired() : field;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFieldKey() {
        return fieldKey;
    }

    public void setFieldKey(String fieldKey) {
        this.fieldKey = fieldKey;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getConditions() {
        return conditions;
    }

    public void setConditions(String conditions) {
        this.conditions = conditions;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public String getWidth() {
        return width;
    }

    public void setWidth(String width) {
        this.width = width;
    }

    public boolean isDetail() {
        return detail;
    }

    public void setDetail(boolean detail) {
        this.detail = detail;
    }

    public boolean isRequired() {
        return required;
    }

    public void setRequired(boolean required) {
        this.required = required;
    }

    public String getVisibleTo() {
        return visibleTo;
    }

    public void setVisibleTo(String visibleTo) {
        this.visibleTo = visibleTo;
    }

    public String getEditableBy() {
        return editableBy;
    }

    public void setEditableBy(String editableBy) {
        this.editableBy = editableBy;
    }}
