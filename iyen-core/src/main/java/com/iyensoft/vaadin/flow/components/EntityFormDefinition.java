package com.iyensoft.vaadin.flow.components;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.vaadin.flow.component.Component;

/**
 * The reusable body of an entity form: its steps, panels, bean factory, required rules, {@link #load(String)} and
 * {@link #save(EntityFormBuilder.Saver)}. It is declared once and rendered by either host, so create and edit stay in
 * one place:
 * <ul>
 *   <li>{@link EntityFormSheet} shows it in a {@link Sheet} launched from the detail or the list;</li>
 *   <li>the page hosts ({@code EntityFormView}, which creates and edits) show it as a route.</li>
 * </ul>
 *
 * <p>The steps are declared with the same callback {@link EntityFormBuilder} uses, so every field, label, required
 * marker, toggle, choice and custom step is available:</p>
 * <pre>{@code
 * EntityFormDefinition<Product> form = EntityFormDefinition.of(Product.class, Product::new, f -> f
 *                 .entityLabel("product")
 *                 .entityNameProperty("name")
 *                 .formStep("Basics", "", s -> s.fields("name", "sku", "price")))
 *         .load(id -> service.findById(Long.parseLong(id)))
 *         .save(p -> { service.save(p); return null; })
 *         .pages(ProductFormView.class, ProductFormView.class);  // one EntityFormView route "products/form/:id?"
 * }</pre>
 *
 * <h3>Sheet or page</h3>
 * {@link #resolve(EntityFormMode)} decides where the form opens. In {@link EntityFormMode#AUTO} (the default) a form
 * with {@link #fieldCount()} below {@link #sheetThreshold()} (default {@value #DEFAULT_SHEET_THRESHOLD}) opens in a
 * sheet, otherwise on a page.
 *
 * <h3>Field-counting rule</h3>
 * {@link #fieldCount()} is the number of <em>editable bound properties</em> across the {@link EntityFormPanel}s of all
 * steps, plus {@link #customContentWeight()} for every step that has custom content:
 * <ul>
 *   <li>text, number, date, select and other inputs count 1 each;</li>
 *   <li>toggles (switches) and choice fields count 1 each, they are inputs the user has to read and decide;</li>
 *   <li>read-only properties count 0, they are not inputs;</li>
 *   <li>the avatar picker counts 0, it is bound to the name field, which is already counted;</li>
 *   <li>a step with document lines or a week grid counts {@value #DEFAULT_CUSTOM_CONTENT_WEIGHT} (default), because
 *       such an editor needs the room of several fields. Change it with {@link #customContentWeight(int)}, or
 *       use {@code 0} to ignore such steps.</li>
 * </ul>
 * The result can be replaced with {@link #fieldCountOverride(int)}.
 *
 * @param <T> the entity type
 * @since 12.0.1
 */
public final class EntityFormDefinition<T> {

    /** Forms with fewer input fields than this open in a sheet in {@link EntityFormMode#AUTO}. */
    public static final int DEFAULT_SHEET_THRESHOLD = 10;

    /** Fields a step with document lines or a week grid counts as, by default. */
    public static final int DEFAULT_CUSTOM_CONTENT_WEIGHT = 5;

    private final Class<T> type;
    private final Supplier<T> factory;
    private final Consumer<EntityFormBuilder<T>> declaration;
    private Function<String, Optional<T>> loader = id -> Optional.empty();
    private EntityFormBuilder.Saver<T> saver;
    private int threshold = DEFAULT_SHEET_THRESHOLD;
    private int customContentWeight = DEFAULT_CUSTOM_CONTENT_WEIGHT;
    private EntityFormMode mode = EntityFormMode.AUTO;
    private Integer fieldCountOverride;
    private String resource;
    private Integer counted;
    private Class<? extends Component> createPage;
    private Class<? extends Component> editPage;
    private String editPath;

    private EntityFormDefinition(Class<T> type, Supplier<T> factory, Consumer<EntityFormBuilder<T>> declaration) {
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.factory = Objects.requireNonNull(factory, "factory must not be null");
        this.declaration = Objects.requireNonNull(declaration, "declaration must not be null");
    }

    /**
     * Declares a form body.
     * @param <T>         the entity type
     * @param type        the entity class
     * @param factory     creates an empty entity for the create form
     * @param declaration declares the entity label, steps and initial values on the form builder. It runs once for every form
     *                    that is built (create, each edit, the field count), so it must not keep state
     * @return a new definition
     */
    public static <T> EntityFormDefinition<T> of(Class<T> type, Supplier<T> factory,
            Consumer<EntityFormBuilder<T>> declaration) {
        return new EntityFormDefinition<>(type, factory, declaration);
    }

    /**
     * How an entity is found from its id, for the edit form.
     * @param loader the lookup
     * @return this
     */
    public EntityFormDefinition<T> load(Function<String, Optional<T>> loader) {
        this.loader = Objects.requireNonNull(loader, "loader must not be null");
        return this;
    }

    /**
     * How the entity is saved, for create and edit alike. The saver returns null when saved, otherwise the message to
     * show. It replaces a saver given in the declaration.
     * @param saver the saver
     * @return this
     */
    public EntityFormDefinition<T> save(EntityFormBuilder.Saver<T> saver) {
        this.saver = Objects.requireNonNull(saver, "saver must not be null");
        return this;
    }

    /**
     * The number of input fields from which {@link EntityFormMode#AUTO} chooses a page. Default
     * {@value #DEFAULT_SHEET_THRESHOLD}: a form with fewer fields opens in a sheet.
     * @param threshold the first field count that opens a page (at least 1)
     * @return this
     */
    public EntityFormDefinition<T> sheetThreshold(int threshold) {
        if (threshold < 1) {
            throw new IllegalArgumentException("threshold must be at least 1");
        }
        this.threshold = threshold;
        return this;
    }

    /**
     * The default mode of this form, used when the host declares none. {@link EntityFormMode#AUTO} by default.
     * @param mode the mode
     * @return this
     */
    public EntityFormDefinition<T> mode(EntityFormMode mode) {
        this.mode = Objects.requireNonNull(mode, "mode must not be null");
        return this;
    }

    /**
     * Names the resource that the permissions of this form belong to: {@code <resource>:CREATE} and
     * {@code <resource>:UPDATE}, asked of {@link AccessPolicy#current()}. By default the lower-case simple name of the
     * entity class. Nothing else needs declaring.
     * @param resource the resource name, e.g. {@code "contacts"}
     * @return this
     */
    public EntityFormDefinition<T> resource(String resource) {
        this.resource = Objects.requireNonNull(resource, "resource must not be null");
        return this;
    }

    /** @return the resource the permissions of this form belong to */
    public String resource() {
        return resource != null ? resource : type.getSimpleName().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Checked every time, never cached: when false the New action is not registered, the sheet does not open or
     * save, and the create page forwards to the root.
     * @return whether the current user may create
     */
    public boolean mayCreate() {
        return AccessPolicy.current().permits(AccessPolicy.key(resource(), AccessPolicy.CREATE));
    }

    /**
     * Checked like {@link #mayCreate()}: when false the Edit action is not shown, the sheet does not open or save,
     * and the edit page forwards to the root.
     * @return whether the current user may edit
     */
    public boolean mayEdit() {
        return AccessPolicy.current().permits(AccessPolicy.key(resource(), AccessPolicy.UPDATE));
    }

    /**
     * Replaces the computed {@link #fieldCount()}, for forms whose size the rule does not reflect.
     * @param count the number of fields to assume
     * @return this
     */
    public EntityFormDefinition<T> fieldCountOverride(int count) {
        this.fieldCountOverride = count;
        return this;
    }

    /**
     * How many fields a step with document lines or a week grid counts as. Default
     * {@value #DEFAULT_CUSTOM_CONTENT_WEIGHT}; {@code 0} ignores such steps.
     * @param weight the weight per step (not negative)
     * @return this
     */
    public EntityFormDefinition<T> customContentWeight(int weight) {
        if (weight < 0) {
            throw new IllegalArgumentException("weight must not be negative");
        }
        this.customContentWeight = weight;
        this.counted = null;
        return this;
    }

    /**
     * The routes that host the form as a page. The create route is opened for "New", the edit route for "Edit" with
     * the id as route parameter {@code :id} when the route declares it, otherwise as the {@code id} query parameter.
     * @param create the create view, for example {@code EntityFormView}
     * @param edit   the edit view, usually the same view as create; may be null when edit is sheet-only
     * @return this
     */
    public EntityFormDefinition<T> pages(Class<? extends Component> create, Class<? extends Component> edit) {
        this.createPage = create;
        this.editPage = edit;
        return this;
    }

    /**
     * The URL template of the edit page when it is not the primary route of the edit view, for example the
     * {@code @RouteAlias} of a view that creates on {@code quotations/new}: {@code "quotations/:id/edit"}.
     * Declare it as a constant used by both the alias and this call.
     * @param template the edit path, containing {@code :id}
     * @return this
     */
    public EntityFormDefinition<T> editPath(String template) {
        if (template != null && !template.contains(":id")) {
            throw new IllegalArgumentException("the edit path must contain :id: " + template);
        }
        this.editPath = template;
        return this;
    }

    /** @return the edit page path template, or null */
    public String editPath() {
        return editPath;
    }

    /** @return the entity class */
    public Class<T> type() {
        return type;
    }

    /** @return the number of input fields from which AUTO opens a page */
    public int sheetThreshold() {
        return threshold;
    }

    /** @return the weight of a step with custom content */
    public int customContentWeight() {
        return customContentWeight;
    }

    /** @return the create page route, or null */
    public Class<? extends Component> createPage() {
        return createPage;
    }

    /** @return the edit page route, or null */
    public Class<? extends Component> editPage() {
        return editPage;
    }

    /** @return the singular label of the entity, e.g. "customer" */
    public String label() {
        return createForm().label();
    }

    /**
     * The size of the form, by the rule described in the class documentation.
     * @return the number of fields
     */
    public int fieldCount() {
        if (fieldCountOverride != null) {
            return fieldCountOverride;
        }
        if (counted == null) {
            EntityFormBuilder.Form<T> probe = createForm();
            counted = probe.inputFieldCount() + customContentWeight * probe.customContentCount();
        }
        return counted;
    }

    /**
     * Decides where the form opens.
     * @param requested the mode the host asks for; null or AUTO leaves it to the definition's own mode
     * @return {@link EntityFormMode#SHEET} or {@link EntityFormMode#PAGE}, never AUTO
     */
    public EntityFormMode resolve(EntityFormMode requested) {
        EntityFormMode effective = requested != null && requested != EntityFormMode.AUTO ? requested : mode;
        if (effective != EntityFormMode.AUTO) {
            return effective;
        }
        return fieldCount() < threshold ? EntityFormMode.SHEET : EntityFormMode.PAGE;
    }

    /**
     * Builds a form for a new entity.
     * @return the form body
     */
    public EntityFormBuilder.Form<T> createForm() {
        return builder(null).build();
    }

    /**
     * Builds a form bound to an existing entity.
     * @param entity the entity to edit
     * @return the form body
     */
    public EntityFormBuilder.Form<T> editForm(T entity) {
        return builder(Objects.requireNonNull(entity, "entity must not be null")).build();
    }

    /**
     * Finds an entity for editing.
     * @param id the identifier
     * @return the entity, if found
     */
    public Optional<T> find(String id) {
        return loader.apply(Objects.requireNonNull(id, "id must not be null"));
    }

    private EntityFormBuilder<T> builder(T existing) {
        EntityFormBuilder<T> builder = EntityFormBuilder.create(type, factory);
        declaration.accept(builder);
        if (saver != null) {
            builder.saveEntity(saver);
        }
        if (existing != null) {
            builder.entityToEdit(existing);
        }
        return builder;
    }
}
