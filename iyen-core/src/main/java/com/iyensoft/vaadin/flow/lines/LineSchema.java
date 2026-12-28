package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.Validator;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.Property;
import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.core.property.PropertySet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The line columns for one {@link LineContext}, resolved from configured {@link LineField}s, and the Holon
 * {@link PropertySet} the lines ({@link PropertyBox}es) are built on.
 * <p>
 * Resolution: fields whose condition does not match the context are dropped; when several fields with the same key
 * match, the most specific condition wins (on a tie, the first declared). A field with key {@link LineKeys#TAX} is
 * expanded into one computed column per active {@link TaxComponent}. The property set always contains the
 * {@link LineKeys} values, shown or not, so the pricing procedure can read and store them.
 */
public final class LineSchema {

    private static final List<LineField> STANDARD = List.of(
            LineField.input(LineKeys.ITEM, "Item", LineField.Type.LOOKUP),
            LineField.input(LineKeys.QUANTITY, "Quantity", LineField.Type.DECIMAL),
            LineField.input(LineKeys.RATE, "Rate", LineField.Type.MONEY),
            LineField.input(LineKeys.DISCOUNT_PCT, "Disc. %", LineField.Type.PERCENT),
            LineField.input(LineKeys.TAX_RATE, "Tax rate", LineField.Type.PERCENT),
            LineField.computed(LineKeys.GROSS, "Gross", LineField.Type.MONEY),
            LineField.computed(LineKeys.LINE_DISCOUNT, "Line discount", LineField.Type.MONEY),
            LineField.computed(LineKeys.NET, "Amount", LineField.Type.MONEY),
            LineField.computed(LineKeys.DOCUMENT_DISCOUNT, "Document discount", LineField.Type.MONEY),
            LineField.computed(LineKeys.TAXABLE, "Taxable", LineField.Type.MONEY),
            LineField.computed(LineKeys.TAX, "Tax", LineField.Type.MONEY),
            LineField.computed(LineKeys.TOTAL, "Total", LineField.Type.MONEY));

    private final LineContext context;
    private final List<LineField> columns;
    private final List<TaxComponent> taxComponents;
    private final Map<String, LineField> fields;
    private final Map<String, Property<?>> properties;
    private final PropertySet<Property<?>> propertySet;

    private LineSchema(LineContext context, List<LineField> columns, List<TaxComponent> taxComponents,
            Map<String, LineField> fields) {
        this.context = context;
        this.columns = List.copyOf(columns);
        this.taxComponents = List.copyOf(taxComponents);
        this.fields = Collections.unmodifiableMap(fields);
        Map<String, Property<?>> props = new LinkedHashMap<>();
        fields.forEach((key, field) -> props.put(key, createProperty(field)));
        this.properties = Collections.unmodifiableMap(props);
        this.propertySet = PropertySet.of(props.values());
    }

    /**
     * Resolves the schema of a context.
     * @param configured    the configured fields of every context
     * @param context       the document context
     * @param taxComponents the tax components active in the context
     * @return the schema
     */
    public static LineSchema resolve(Collection<LineField> configured, LineContext context,
            List<TaxComponent> taxComponents) {
        Map<String, LineField> chosen = new LinkedHashMap<>();
        for (LineField field : configured) {
            if (!context.matches(field.when())) {
                continue;
            }
            LineField current = chosen.get(field.key());
            if (current == null || LineContext.specificity(field.when()) > LineContext.specificity(current.when())) {
                chosen.put(field.key(), field);
            }
        }
        List<LineField> ordered = new ArrayList<>(chosen.values());
        ordered.sort(Comparator.comparingInt(LineField::order));

        List<LineField> columns = new ArrayList<>();
        Map<String, LineField> all = new LinkedHashMap<>();
        for (LineField field : ordered) {
            if (LineKeys.TAX.equals(field.key())) {
                for (TaxComponent component : taxComponents) {
                    LineField column = taxColumn(component, field);
                    columns.add(column);
                    all.put(column.key(), column);
                }
            } else {
                columns.add(field);
                all.put(field.key(), field);
            }
        }
        STANDARD.forEach(field -> all.putIfAbsent(field.key(), field));
        taxComponents.forEach(component -> all.putIfAbsent(LineKeys.tax(component.code()),
                taxColumn(component, LineField.computed(LineKeys.TAX, null, LineField.Type.MONEY))));
        return new LineSchema(context, columns, taxComponents, all);
    }

    private static LineField taxColumn(TaxComponent component, LineField placeholder) {
        return new LineField(LineKeys.tax(component.code()), component.label(), LineField.Kind.COMPUTED,
                LineField.Type.MONEY, Map.of(), placeholder.order(), placeholder.width(), placeholder.detail(), false,
                placeholder.visibleTo(), placeholder.editableBy());
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static Property<?> createProperty(LineField field) {
        PathProperty.PathPropertyBuilder builder = PathProperty.create(field.key(), field.type().javaType())
                .message(field.label())
                .withConfiguration(LineField.CONFIG, field);
        if (field.required() && !field.isComputed()) {
            builder.withValidator(Validator.notNull());
        }
        return builder;
    }

    /** @return the document context */
    public LineContext context() {
        return context;
    }

    /** @return the columns to show, in order, including detail columns */
    public List<LineField> columns() {
        return columns;
    }

    /**
     * @param withDetails include the detail columns
     * @return the columns to show, in order
     */
    public List<LineField> columns(boolean withDetails) {
        return withDetails ? columns : columns.stream().filter(f -> !f.detail()).toList();
    }

    /** @return the active tax components, in order */
    public List<TaxComponent> taxComponents() {
        return taxComponents;
    }

    /** @return every line property: the columns and the standard {@link LineKeys} values */
    public PropertySet<Property<?>> propertySet() {
        return propertySet;
    }

    /**
     * @param key a line key
     * @return the field behind the key, if in the schema
     */
    public Optional<LineField> field(String key) {
        return Optional.ofNullable(fields.get(key));
    }

    /**
     * @param key a line key
     * @return the property, if in the schema
     */
    public Optional<Property<?>> property(String key) {
        return Optional.ofNullable(properties.get(key));
    }

    /**
     * @param key  a line key
     * @param type the expected value type
     * @param <T>  the value type
     * @return the property
     * @throws IllegalArgumentException when missing or of another type
     */
    @SuppressWarnings("unchecked")
    public <T> Property<T> property(String key, Class<T> type) {
        Property<?> property = properties.get(key);
        if (property == null || !type.isAssignableFrom(property.getType())) {
            throw new IllegalArgumentException("No line property " + key + " of type " + type.getName());
        }
        return (Property<T>) property;
    }

    /**
     * @return an empty line; values are validated on {@link PropertyBox#validate()}, not while editing
     */
    public PropertyBox newLine() {
        return PropertyBox.builder(propertySet).invalidAllowed(true).build();
    }

    /**
     * Moves a line to this schema, e.g. after the country changed: values whose key and type exist here are kept,
     * the others are dropped.
     * @param line a line of any schema
     * @return a new line of this schema
     */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public PropertyBox adopt(PropertyBox line) {
        PropertyBox target = newLine();
        for (Property source : line) {
            Property<?> property = properties.get(source.getName());
            if (property != null && property.getType().equals(source.getType())) {
                target.setValue((Property) property, line.getValue(source));
            }
        }
        return target;
    }

    /**
     * @param line a line of this schema
     * @param key  a line key
     * @return the value, {@code null} when not set or not in the schema
     */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public Object get(PropertyBox line, String key) {
        Property property = properties.get(key);
        return property == null ? null : line.getValue(property);
    }

    /**
     * @param line  a line of this schema
     * @param key   a line key
     * @param value the value, of the field's type
     */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public void set(PropertyBox line, String key, Object value) {
        Property property = properties.get(key);
        if (property == null) {
            throw new IllegalArgumentException("No line property " + key);
        }
        line.setValue(property, value);
    }

    /**
     * Sets a value stored as text, e.g. an extra column kept in a key/value attribute: the text is converted to the
     * type of the line property. Keys that are not in this schema are ignored.
     *
     * @param line a line of this schema
     * @param key  a line key
     * @param text the value as text, {@code null} or blank to clear it
     */
    public void setText(PropertyBox line, String key, String text) {
        Optional<Property<?>> property = property(key);
        if (property.isEmpty()) {
            return;
        }
        Class<?> type = property.get().getType();
        String value = text == null ? "" : text.trim();
        Object converted;
        if (value.isEmpty()) {
            converted = null;
        } else if (type == Integer.class) {
            converted = new BigDecimal(value).intValueExact();
        } else if (type == BigDecimal.class) {
            converted = new BigDecimal(value);
        } else if (type == java.time.LocalDate.class) {
            converted = java.time.LocalDate.parse(value);
        } else if (type == Boolean.class) {
            converted = Boolean.valueOf(value);
        } else {
            converted = value;
        }
        set(line, key, converted);
    }

    /**
     * @param line a line of this schema
     * @param key  a numeric line key
     * @return the value as a decimal, zero when not set
     */
    public BigDecimal decimal(PropertyBox line, String key) {
        Object value = get(line, key);
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        return BigDecimal.ZERO;
    }
}
