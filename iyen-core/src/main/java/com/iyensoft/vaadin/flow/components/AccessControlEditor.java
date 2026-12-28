package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.Property;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.function.SerializableRunnable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.math.BigDecimal;
import java.util.Currency;

/**
 * An application-neutral editor for role groups and their capability grants.
 *
 * <p>Changes are staged in the component until Save is clicked. The application receives the new immutable
 * {@link Definition} through its save handler and is responsible for persisting it and enforcing its permissions.
 * Cancel restores the last definition supplied to or successfully saved by this component.</p>
 */
@StyleSheet("context://access-control-editor.css")
public class AccessControlEditor extends Div {

    private static final PathProperty<String> NAME = PathProperty.create("name", String.class);
    private static final PathProperty<String> DESCRIPTION = PathProperty.create("description", String.class);
    private static final PathProperty<String> CATEGORY = PathProperty.create("category", String.class);
    private static final PathProperty<String> ACTION = PathProperty.create("action", String.class);
    private static final PathProperty<Integer> RANK = PathProperty.create("rank", Integer.class);

    private Definition savedDefinition;
    private final List<MutableRoleGroup> roleGroups = new ArrayList<>();
    private final List<MutablePermissionMatrix> matrices = new ArrayList<>();
    private final List<TextField> requiredFields = new ArrayList<>();
    private Button saveButton;
    private Button cancelButton;
    private Span validationMessage;
    private MaterialHeader policyHeader;
    private final List<ScopeDefinition> vocabulary = new ArrayList<>();
    private final List<RoleScopes> roleScopes = new ArrayList<>();
    private final List<Plan> plans = new ArrayList<>();
    private final List<SeatRule> seatRules = new ArrayList<>();
    private String scopeNote = "";
    private String billingNote = "";
    private String planNotice = "";
    private final Map<Component, String> recordErrors = new LinkedHashMap<>();
    private boolean dirty;
    private List<Action> actions;
    private EditingPolicy editingPolicy = EditingPolicy.fullAuthoring();
    private boolean roleHierarchyVisible = true;
    private String version = "";
    private Function<SaveRequest, SaveResult> saveHandler;

    public AccessControlEditor() {
        addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR);
        getElement().setAttribute("role", "region");
    }

    public Definition getDefinition() {
        return savedDefinition;
    }

    public boolean isDirty() {
        return dirty;
    }

    public String getVersion() {
        return version;
    }

    /**
     * Configures the application's authoritative action catalog. When present, all capabilities must bind to it.
     * An empty catalog intentionally allows no action bindings; omitting it retains document-authoring mode.
     */
    public void setActions(List<Action> actions) {
        List<Action> copy = List.copyOf(actions);
        Set<String> keys = new LinkedHashSet<>();
        for (Action action : copy) {
            if (!keys.add(action.key())) {
                throw new IllegalArgumentException("Duplicate action key: " + action.key());
            }
        }
        this.actions = copy;
        if (savedDefinition != null) {
            render();
        }
    }

    public void setEditingPolicy(EditingPolicy editingPolicy) {
        this.editingPolicy = Objects.requireNonNull(editingPolicy, "editingPolicy");
        if (savedDefinition != null) {
            render();
        }
    }

    public void setSaveHandler(Function<SaveRequest, SaveResult> saveHandler) {
        this.saveHandler = Objects.requireNonNull(saveHandler, "saveHandler");
    }

    /** Omits role metadata when a host already presents it; the saved definition remains complete. */
    public void setRoleHierarchyVisible(boolean visible) {
        roleHierarchyVisible = visible;
        if (savedDefinition != null) {
            render();
        }
    }

    public void setDefinition(Definition definition) {
        setDefinition(definition, "");
    }

    /** Loads a snapshot and its opaque application-owned concurrency token, discarding the current draft. */
    public void setDefinition(Definition definition, String version) {
        savedDefinition = Objects.requireNonNull(definition, "definition");
        this.version = Objects.requireNonNull(version, "version");
        loadDraft(definition);
        render();
    }

    public Registration addSaveListener(ComponentEventListener<SaveEvent> listener) {
        return addListener(SaveEvent.class, listener);
    }

    public Registration addCancelListener(ComponentEventListener<CancelEvent> listener) {
        return addListener(CancelEvent.class, listener);
    }

    private void loadDraft(Definition definition) {
        recordErrors.clear();
        roleGroups.clear();
        matrices.clear();
        Foundation foundation = definition.foundation();
        vocabulary.clear();
        vocabulary.addAll(foundation.vocabulary());
        roleScopes.clear();
        roleScopes.addAll(foundation.roleScopes());
        plans.clear();
        plans.addAll(foundation.plans());
        seatRules.clear();
        seatRules.addAll(foundation.seatRules());
        scopeNote = foundation.scopeNote();
        billingNote = foundation.billingNote();
        planNotice = foundation.planNotice();
        definition.roleGroups().forEach(group -> roleGroups.add(new MutableRoleGroup(group)));
        definition.permissionMatrices().forEach(matrix -> matrices.add(new MutablePermissionMatrix(matrix)));
        dirty = false;
    }

    private void render() {
        if (!recordErrors.isEmpty()) {
            showError(String.join(" ", recordErrors.values()));
            return;
        }
        removeAll();
        requiredFields.clear();
        getElement().setAttribute("aria-label", savedDefinition.title());

        policyHeader = Components.materialHeader().headline(savedDefinition.title())
                .subtitle(Components.span().text(savedDefinition.description()).build()).build();
        add(policyHeader);
        int number = 1;
        if (roleHierarchyVisible) {
            add(specSection(number++, localize("Role hierarchy", "access_control.role_hierarchy_title"),
                    localize("Independent role groups. A role in one trust boundary never implies a role in another.",
                            "access_control.role_hierarchy_description"),
                    renderRoleHierarchy()));
        }
        for (MutablePermissionMatrix matrix : matrices) {
            MutableRoleGroup group = roleGroups.stream().filter(item -> item.id.equals(matrix.roleGroupId))
                    .findFirst().orElseThrow();
            add(specSection(number++, matrix.title, matrix.description, renderMatrix(group, matrix)));
        }
        if (editingPolicy.scopesEditable() || !vocabulary.isEmpty() || !roleScopes.isEmpty()
                || !scopeNote.isBlank()) {
            add(specSection(number++, localize("Scope vocabulary", "access_control.scope_vocabulary_title"),
                    localize("Shared scope labels and their meaning, with the scopes associated with each role.",
                            "access_control.scope_vocabulary_description"),
                    renderVocabulary()));
        }
        if (editingPolicy.plansEditable() || editingPolicy.seatRulesEditable() || !plans.isEmpty()
                || !seatRules.isEmpty() || !billingNote.isBlank() || !planNotice.isBlank()) {
            add(specSection(number, localize("Seats & plan rules", "access_control.seats_rules_title"),
                    localize("Plan pricing, included seats, seat caps and the rules governing the seat lifecycle.",
                            "access_control.seats_rules_description"),
                    renderPlans()));
        }
        renderActions();
        updateActions();
    }

    private Component renderRoleHierarchy() {
        Div ladders = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_COLUMNS);
        for (MutableRoleGroup group : roleGroups) {
            Div ladder = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_LADDER);
            Div editor = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_GROUP_EDITOR);
            editor.add(renderRoleGroup(group));
            for (MutableRole role : group.roles) {
                Div rung = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_RUNG);
                if (role.rank != null) {
                    rung.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_RANK, Integer.toString(role.rank)));
                }
                rung.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ROLE_NAME, role.name),
                        text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_MUTED, role.description));
                ladder.add(rung);
                editor.add(Components.panel().header(role.name).content(renderRole(group, role)).build());
            }
            ladders.add(editPanel(group.name, group.description, ladder, editor,
                    editingPolicy.roleGroupsEditable() || editingPolicy.rolesEditable()
                            || editingPolicy.matricesEditable()));
        }
        Button addGroup = Components.button(LocalizationProvider.localize(
                "Add role group", "access_control.add_role_group"), event -> {
            MutableRoleGroup group = new MutableRoleGroup(UUID.randomUUID().toString(),
                    localize("New role group", "access_control.default_role_group"), "", new ArrayList<>());
            roleGroups.add(group);
            markChanged();
            render();
        });
        addGroup.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ADD);
        addGroup.setEnabled(editingPolicy.roleGroupsEditable());
        Div hierarchy = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_HIERARCHY);
        hierarchy.add(ladders, addGroup);
        return hierarchy;
    }

    private static Div block(String className) {
        return Components.div().styleName(className).build();
    }

    private static String localize(String defaultText, String key, Object... arguments) {
        return LocalizationProvider.localize(defaultText, key, arguments);
    }

    private static String recordFieldLabel(String field) {
        return switch (field) {
            case "Scope name" -> localize("Scope name", "access_control.field_scope_name");
            case "Scope type" -> localize("Scope type", "access_control.field_scope_type");
            case "Assignment target" -> localize("Assignment target", "access_control.field_assignment_target");
            case "Grants" -> localize("Grants", "access_control.grants");
            case "Scope note" -> localize("Scope note", "access_control.field_scope_note");
            case "Plan name" -> localize("Plan name", "access_control.field_plan_name");
            case "Currency" -> localize("Currency", "access_control.field_currency");
            case "Monthly base" -> localize("Monthly base", "access_control.field_monthly_base");
            case "Included seats" -> localize("Included seats", "access_control.field_included_seats");
            case "Extra seat price" -> localize("Extra seat price", "access_control.field_extra_seat_price");
            case "Seat cap" -> localize("Seat cap", "access_control.field_seat_cap");
            case "Billing note" -> localize("Billing note", "access_control.field_billing_note");
            case "Rule title" -> localize("Rule title", "access_control.field_rule_title");
            case "Rule description" -> localize("Rule description", "access_control.field_rule_description");
            case "Plan notice" -> localize("Plan notice", "access_control.plan_notice");
            default -> field;
        };
    }

    private static Span text(String className, String value) {
        return Components.span().text(value).styleName(className).build();
    }

    private static Panel specSection(int number, String title, String description, Component content) {
        Panel section;
        if (content instanceof Panel panel) {
            section = panel;
            section.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_SECTION);
            section.getChildren().filter(MaterialHeader.class::isInstance).map(MaterialHeader.class::cast)
                    .forEach(header -> header.addToLeading(
                            text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_SECTION_NUMBER, String.format("%02d", number))));
        } else {
            section = Components.panel().withoutPadding().styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_SECTION)
                    .elementConfiguration(element -> {
                        element.setAttribute("role", "region");
                        element.setAttribute("aria-label", title);
                        element.setAttribute("data-section", String.format("%02d", number));
                    })
                    .header(Components.materialHeader().headline(title)
                            .subtitle(Components.span().text(description).build())
                            .leading(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_SECTION_NUMBER, String.format("%02d", number)))
                            .build())
                    .content(content).build();
        }
        if (content instanceof Panel) {
            section.getElement().setAttribute("role", "region");
            section.getElement().setAttribute("aria-label", title);
            section.getElement().setAttribute("data-section", String.format("%02d", number));
        }
        return section;
    }

    private Panel editPanel(String title, String note, Component summary, Component fields, boolean editable) {
        return editPanel(title, note, summary, () -> fields, editable, false);
    }

    private Panel editPanel(String title, String note, Component summary,
                            SerializableSupplier<Component> fields, boolean editable) {
        return editPanel(title, note, summary, fields, editable, true);
    }

    private Panel editPanel(String title, String note, Component summary,
                            SerializableSupplier<Component> fields, boolean editable, boolean lazy) {
        Div body = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_EDIT_BODY);
        body.setVisible(false);
        SerializableRunnable initialize = () -> {
            if (body.getComponentCount() == 0) {
                body.add(fields.get(), Components.button(
                        LocalizationProvider.localize("Done", "access_control.done"), done -> render()));
            }
        };
        if (!lazy) {
            initialize.run();
        }
        Button toggle = Components.button().text(LocalizationProvider.localize("Edit", "access_control.edit"))
                .ariaLabel(localize("Edit " + title, "access_control.edit_aria", title))
                .enabled(editable)
                .tertiary().small()
                .elementConfiguration(element -> element.setAttribute("aria-expanded", "false"))
                .onClick(event -> {
                    initialize.run();
                    body.setVisible(!body.isVisible());
                    event.getSource().getElement()
                            .setAttribute("aria-expanded", Boolean.toString(body.isVisible()));
                }).build();
        Panel panel = Components.panel().withoutPadding().styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_CARD)
                .header(Components.materialHeader().headline(title)
                        .subtitle(Components.span().text(note).build()).trailing(toggle).build())
                .content(summary, body).build();
        return panel;
    }

    private Component renderRoleGroup(MutableRoleGroup group) {
        Div card = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_GROUP);

        Div heading = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_GROUP_HEADING);
        Button remove = Components.button(LocalizationProvider.localize(
                "Remove group", "access_control.remove_group"), event -> {
            roleGroups.remove(group);
            matrices.removeIf(matrix -> matrix.roleGroupId.equals(group.id));
            roleScopes.removeIf(assignment -> assignment.roleGroupId().equals(group.id));
            markChanged();
            render();
        });
        remove.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_REMOVE);
        remove.setEnabled(editingPolicy.roleGroupsEditable() && canRemoveGroup(group));
        heading.add(remove);
        card.add(heading);

        TextField name = requiredTextField(localize("Group name", "access_control.group_name"),
                group.name, value -> group.name = value);
        TextArea description = textArea(localize("Description", "access_control.description"),
                group.description, value -> group.description = value);
        name.setReadOnly(!editingPolicy.roleGroupsEditable());
        description.setReadOnly(!editingPolicy.roleGroupsEditable());
        EntityFormPanel<?> fields = formPanel(NAME, DESCRIPTION)
                .configure(form -> form.bind(NAME, Input.from(name)).bind(DESCRIPTION, Input.from(description)))
                .build();
        card.add(fields);

        Div roles = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ROLES);
        Button addRole = Components.button(LocalizationProvider.localize(
                "Add role", "access_control.add_role"), event -> {
            MutableRole role = new MutableRole(UUID.randomUUID().toString(),
                    localize("New role", "access_control.default_role"), "", null);
            group.roles.add(role);
            roleScopes.add(new RoleScopes(group.id, role.id, List.of()));
            matricesFor(group.id).forEach(matrix -> matrix.capabilities.forEach(capability ->
                    capability.grants.put(role.id, new MutableGrant(Grant.none()))));
            markChanged();
            render();
        });
        addRole.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ADD);
        addRole.setEnabled(editingPolicy.rolesEditable());
        roles.add(addRole);
        card.add(roles);

        Button addMatrix = Components.button(LocalizationProvider.localize(
                "Add capability matrix", "access_control.add_matrix"), event -> {
            matrices.add(new MutablePermissionMatrix(UUID.randomUUID().toString(), group.id,
                    localize("New capability matrix", "access_control.default_matrix"), "", new ArrayList<>()));
            markChanged();
            render();
        });
        addMatrix.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ADD);
        addMatrix.setEnabled(editingPolicy.matricesEditable());
        card.add(addMatrix);
        return card;
    }

    private Component renderRole(MutableRoleGroup group, MutableRole role) {
        Div row = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ROLE);
        TextField name = requiredTextField(localize("Role name", "access_control.role_name"),
                role.name, value -> role.name = value);
        TextArea description = textArea(localize("Role description", "access_control.role_description"),
                role.description, value -> role.description = value);
        boolean editable = editingPolicy.rolesEditable() && !editingPolicy.protectedRoleIds().contains(role.id);
        name.setReadOnly(!editable);
        description.setReadOnly(!editable);
        IntegerField rank = new IntegerField(LocalizationProvider.localize("Rank", "access_control.rank_label"));
        rank.setMin(1);
        rank.setStepButtonsVisible(true);
        rank.setReadOnly(!editable);
        if (role.rank != null) {
            rank.setValue(role.rank);
        }
        rank.addValueChangeListener(event -> {
            role.rank = event.getValue();
            markChanged();
        });
        Button remove = Components.button(LocalizationProvider.localize(
                "Remove role", "access_control.remove_role"), event -> {
            group.roles.remove(role);
            roleScopes.removeIf(assignment -> assignment.roleGroupId().equals(group.id)
                    && assignment.roleId().equals(role.id));
            matricesFor(group.id).forEach(matrix -> matrix.capabilities.forEach(
                    capability -> capability.grants.remove(role.id)));
            markChanged();
            render();
        });
        remove.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_REMOVE);
        remove.setEnabled(editable);
        EntityFormPanel<?> fields = formPanel(NAME, RANK, DESCRIPTION)
                .configure(form -> form.bind(NAME, Input.from(name))
                        .bind(RANK, Input.from(rank)).bind(DESCRIPTION, Input.from(description)))
                .<FormLayout>withPostProcessor((layout, property, input) -> {
                    if (DESCRIPTION.equals(property)) {
                        layout.setColspan(input.getComponent(), 2);
                    }
                })
                .build();
        row.add(fields, remove);
        return row;
    }

    private Component renderMatrix(MutableRoleGroup group, MutablePermissionMatrix matrix) {
        Div card = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_MATRIX);

        Div metadata = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_MATRIX_METADATA);
        Button removeMatrix = Components.button(LocalizationProvider.localize(
                "Remove matrix", "access_control.remove_matrix"), event -> {
            matrices.remove(matrix);
            markChanged();
            render();
        });
        removeMatrix.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_REMOVE);
        removeMatrix.setEnabled(editingPolicy.matricesEditable() && canRemoveMatrix(matrix));
        metadata.add(removeMatrix);

        TextField matrixName = requiredTextField(localize("Matrix name", "access_control.matrix_name"),
                matrix.title, value -> matrix.title = value);
        TextArea matrixDescription = textArea(localize("Matrix description", "access_control.matrix_description"),
                matrix.description, value -> matrix.description = value);
        matrixName.setReadOnly(!editingPolicy.matricesEditable());
        matrixDescription.setReadOnly(!editingPolicy.matricesEditable());
        EntityFormPanel<?> matrixFields = formPanel(NAME, DESCRIPTION)
                .configure(form -> form.bind(NAME, Input.from(matrixName))
                        .bind(DESCRIPTION, Input.from(matrixDescription)))
                .build();
        metadata.add(matrixFields);
        Div legend = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_LEGEND);
        legend.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_FULL, localize("Full", "access_control.grant_full")),
                text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_MUTED,
                        localize("Everything in scope", "access_control.grant_full_description")));
        if (actions == null || actions.stream().anyMatch(action -> !action.scopes().isEmpty())) {
            legend.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_SCOPED, localize("Scoped", "access_control.grant_scoped")),
                    text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_MUTED,
                            localize("Limited to a subset", "access_control.grant_scoped_description")));
        }
        legend.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_NONE, localize("No access", "access_control.grant_none")));
        card.add(legend);
        ComparisonMatrix comparison = Components.comparisonMatrix()
                .heading(localize("Capability", "access_control.capability"))
                .styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_COMPARISON)
                .elementConfiguration(element -> {
                    element.setAttribute("role", "region");
                    element.setAttribute("aria-label",
                            localize("{0} comparison", "access_control.comparison_aria", matrix.title));
                    element.setAttribute("tabindex", "0");
                }).build();
        group.roles.forEach(role -> comparison.addColumn(role.name));
        comparison.addColumn(localize("Notes", "access_control.notes"));
        Map<MutableCapability, Component> capabilityCards = new LinkedHashMap<>();
        TextField search = new TextField(LocalizationProvider.localize(
                "Search capabilities", "access_control.search_label"));
        search.setPlaceholder(LocalizationProvider.localize("Name, category or action key",
                "access_control.search_placeholder"));
        search.setValue(matrix.search);
        search.setValueChangeMode(ValueChangeMode.EAGER);
        TextField categoryFilter = new TextField(LocalizationProvider.localize(
                "Filter category", "access_control.category_filter_label"));
        categoryFilter.setValue(matrix.categoryFilter);
        categoryFilter.setValueChangeMode(ValueChangeMode.EAGER);
        Runnable filter = () -> capabilityCards.forEach((capability, component) -> {
            String text = (capability.name + " " + capability.category + " " + capability.actionKey)
                    .toLowerCase(java.util.Locale.ROOT);
            component.setVisible(text.contains(matrix.search.toLowerCase(java.util.Locale.ROOT))
                    && capability.category.toLowerCase(java.util.Locale.ROOT)
                    .contains(matrix.categoryFilter.toLowerCase(java.util.Locale.ROOT)));
        });
        search.addValueChangeListener(event -> {
            matrix.search = event.getValue();
            filter.run();
        });
        categoryFilter.addValueChangeListener(event -> {
            matrix.categoryFilter = event.getValue();
            filter.run();
        });
        EntityFormPanel<?> filters = formPanel(NAME, CATEGORY)
                .configure(form -> form.bind(NAME, Input.from(search)).bind(CATEGORY, Input.from(categoryFilter)))
                .build();
        card.add(filters);
        if (matrix.capabilities.isEmpty()) {
            Span empty = Components.span().text(LocalizationProvider.localize(
                    "No capabilities defined yet.", "access_control.capabilities_empty"))
                    .styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_EMPTY).build();
            card.add(empty);
        }
        String category = null;
        for (MutableCapability capability : matrix.capabilities) {
            if (!capability.category.equals(category)) {
                category = capability.category;
                if (!category.isBlank()) {
                    comparison.addGroup(category);
                }
            }
            List<Component> cells = new ArrayList<>();
            for (MutableRole role : group.roles) {
                cells.add(renderGrantCell(role, capability, capability.grants.get(role.id)));
            }
            cells.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_NOTES, capability.description));
            var row = comparison.addRow(capability.name, cells.toArray(Component[]::new));
            metadata.add(Components.panel().header(capability.name)
                    .content(renderCapability(group, matrix, capability)).build());
            row.getElement().setAttribute("data-capability", capability.id);
            capabilityCards.put(capability, row);
        }
        card.add(comparison);
        filter.run();
        Button addCapability = Components.button(LocalizationProvider.localize(
                "Add capability", "access_control.add_capability"), event -> {
            MutableCapability capability = new MutableCapability(UUID.randomUUID().toString(), "",
                    localize("New capability", "access_control.default_capability"), "", new LinkedHashMap<>());
            group.roles.forEach(role -> capability.grants.put(role.id, new MutableGrant(Grant.none())));
            matrix.capabilities.add(capability);
            matrix.search = "";
            matrix.categoryFilter = "";
            markChanged();
            render();
        });
        addCapability.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ADD);
        addCapability.setEnabled(editingPolicy.capabilitiesEditable());
        metadata.add(addCapability);
        return editPanel(matrix.title, matrix.description, card, metadata,
                editingPolicy.matricesEditable() || editingPolicy.capabilitiesEditable());
    }

    private Component renderCapability(MutableRoleGroup group, MutablePermissionMatrix matrix,
                                      MutableCapability capability) {
        Div card = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_CAPABILITY);
        card.getElement().setAttribute("role", "group");
        card.getElement().setAttribute("aria-label", capability.name);

        Div heading = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_CAPABILITY_HEADING);
        boolean editable = editingPolicy.capabilitiesEditable()
                && !editingPolicy.protectedCapabilityIds().contains(capability.id);
        TextField name = requiredTextField(localize("Capability name", "access_control.capability_name"),
                capability.name, value -> {
            capability.name = value;
            card.getElement().setAttribute("aria-label", value);
        });
        name.setReadOnly(!editable);
        Button remove = Components.button(LocalizationProvider.localize(
                "Remove capability", "access_control.remove_capability"), event -> {
            matrix.capabilities.remove(capability);
            markChanged();
            render();
        });
        remove.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_REMOVE);
        remove.setEnabled(editable);
        heading.add(remove);
        card.add(heading);

        TextField category = textField(localize("Category", "access_control.category"),
                capability.category, value -> capability.category = value);
        TextArea notes = textArea(localize("Notes", "access_control.notes"),
                capability.description, value -> capability.description = value);
        category.setReadOnly(!editable);
        notes.setReadOnly(!editable);
        Select<String> action = new Select<>();
        if (actions != null) {
            action.setLabel(LocalizationProvider.localize("Application action", "access_control.action_label"));
            action.setItems(actions.stream().map(Action::key).toList());
            action.setItemLabelGenerator(key -> findAction(key).name() + " (" + key + ")");
            if (!capability.actionKey.isBlank() && findAction(capability.actionKey) != null) {
                action.setValue(capability.actionKey);
            }
            action.setReadOnly(!editable);
            action.setRequiredIndicatorVisible(true);
            action.addValueChangeListener(event -> {
                capability.actionKey = event.getValue() == null ? "" : event.getValue();
                // Changing the binding must never carry permissions to a different application action.
                capability.grants.replaceAll((roleId, grant) -> new MutableGrant(Grant.none()));
                markChanged();
                render();
            });
        }
        EntityFormPanel<?> details = formPanel(actions != null
                ? new Property<?>[]{NAME, CATEGORY, ACTION, DESCRIPTION}
                : new Property<?>[]{NAME, CATEGORY, DESCRIPTION})
                .configure(form -> {
                    form.bind(NAME, Input.from(name)).bind(CATEGORY, Input.from(category))
                            .bind(DESCRIPTION, Input.from(notes));
                    if (actions != null) {
                        form.bind(ACTION, Input.from(action));
                    }
                })
                .<FormLayout>withPostProcessor((layout, property, input) -> {
                    if (ACTION.equals(property) || DESCRIPTION.equals(property)) {
                        layout.setColspan(input.getComponent(), 2);
                    }
                })
                .build();
        details.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_CAPABILITY_DETAILS);
        card.add(details);

        return card;
    }

    private Component renderGrantCell(MutableRole role, MutableCapability capability, MutableGrant grant) {
        Select<String> select = new Select<>();
        select.setLabel(capability.name + " - " + role.name);
        select.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_GRANT_SELECT);
        Map<String, Grant> options = new LinkedHashMap<>();
        options.put("none", Grant.none());
        options.put("full", Grant.full());
        Action action = findAction(capability.actionKey);
        if (actions == null) {
            options.put("scoped", Grant.scoped(
                    grant.kind == GrantKind.SCOPED ? grant.label
                            : localize("Scoped", "access_control.grant_scoped")));
        } else if (action != null) {
            action.scopes().forEach(scope -> options.put("scope:" + scope.id(),
                    Grant.scoped(scope.id(), scope.name())));
        }
        String selected = grant.kind == GrantKind.FULL ? "full" : grant.kind == GrantKind.NONE ? "none"
                : actions == null ? "scoped" : "scope:" + grant.scopeId;
        // Keep invalid loaded bindings visible; validation rejects them rather than silently granting something else.
        options.putIfAbsent(selected, grant.toRecord());
        select.setItems(options.keySet());
        select.setItemLabelGenerator(key -> switch (options.get(key).kind()) {
            case NONE -> localize("No access", "access_control.grant_none");
            case FULL -> localize("Full", "access_control.grant_full");
            case SCOPED -> options.get(key).label();
        });
        select.setValue(selected);
        select.getElement().setAttribute("data-grant", grant.kind.name().toLowerCase(java.util.Locale.ROOT));
        select.setReadOnly(!editingPolicy.grantsEditable() || (actions != null && action == null));
        select.addValueChangeListener(event -> {
            Grant updated = options.get(event.getValue());
            if (updated != null) {
                grant.kind = updated.kind();
                grant.label = updated.label();
                grant.scopeId = updated.scopeId();
                select.getElement().setAttribute("data-grant",
                        grant.kind.name().toLowerCase(java.util.Locale.ROOT));
                markChanged();
            }
        });
        if (actions == null) {
            TextField label = requiredTextField(localize("Scope label for {0} - {1}",
                    "access_control.scope_label", capability.name, role.name),
                    grant.label, value -> {
                        grant.label = value;
                        if (grant.kind == GrantKind.SCOPED) {
                            options.put("scoped", Grant.scoped(value));
                        }
                    });
            label.setReadOnly(!editingPolicy.grantsEditable());
            label.setVisible(grant.kind == GrantKind.SCOPED);
            select.addValueChangeListener(event -> label.setVisible("scoped".equals(event.getValue())));
            Div cell = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_GRANT_CELL);
            cell.add(select, label);
            return cell;
        }
        return select;
    }

    private Component renderVocabulary() {
        Div content = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_VOCABULARY);
        Div cards = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_COLUMNS);
        for (MutableRoleGroup group : roleGroups) {
            for (MutableRole role : group.roles) {
                if (!roleScopes.isEmpty() && roleScopes.stream().noneMatch(item ->
                        item.roleGroupId().equals(group.id) && item.roleId().equals(role.id))) {
                    continue;
                }
                List<String> assigned = roleScopes.stream()
                        .filter(item -> item.roleGroupId().equals(group.id) && item.roleId().equals(role.id))
                        .map(RoleScopes::scopeIds).findFirst().orElse(List.of());
                Div chips = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_CHIPS);
                vocabulary.stream().filter(scope -> assigned.contains(scope.id()))
                        .forEach(scope -> chips.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_SCOPED, scope.name())));
                if (assigned.isEmpty()) {
                    chips.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_MUTED, localize("No role scopes assigned.",
                            "access_control.no_role_scopes")));
                }
                cards.add(editPanel(role.name + " scopes",
                        group.name + (role.rank == null ? "" : " - rank " + role.rank), chips,
                        () -> renderScopeAssignments(group, role), editingPolicy.scopesEditable()));
            }
        }
        content.add(cards);
        ComparisonMatrix table = Components.comparisonMatrix()
                .heading(localize("Scope string", "access_control.scope_string"))
                .column(localize("Type", "access_control.type"))
                .column(localize("Grants", "access_control.grants"))
                .styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_VOCABULARY_TABLE).build();
        Div vocabularyEditor = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_VOCABULARY_EDITOR);
        for (ScopeDefinition scope : vocabulary) {
            table.addRow(scope.name(), text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_MUTED, scope.type()),
                    text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_NOTES, scope.description()));
            Map<String, String> values = new LinkedHashMap<>();
            values.put("Scope name", scope.name());
            values.put("Scope type", scope.type());
            values.put("Assignment target", scope.target().name());
            values.put("Grants", scope.description());
            Div editor = recordEditor(values, editingPolicy.scopesEditable(), updated -> {
                if (!Set.of("ROLE", "USER").contains(updated.get("Assignment target"))) {
                    return localize("Assignment target must be ROLE or USER.",
                            "access_control.validation_assignment_target");
                }
                ScopeTarget target = ScopeTarget.valueOf(updated.get("Assignment target"));
                if (target == ScopeTarget.USER && roleScopes.stream()
                        .anyMatch(item -> item.scopeIds().contains(scope.id()))) {
                    return localize("Remove this scope from roles before making it user-assigned.",
                            "access_control.validation_scope_assigned");
                }
                vocabulary.replaceAll(item -> item.id().equals(scope.id())
                        ? new ScopeDefinition(scope.id(), updated.get("Scope name"),
                                updated.get("Scope type"), updated.get("Grants"), target) : item);
                return "";
            });
            Button remove = Components.button(LocalizationProvider.localize(
                    "Remove scope", "access_control.remove_scope"), event -> {
                vocabulary.removeIf(item -> item.id().equals(scope.id()));
                recordErrors.remove(editor);
                markChanged();
                render();
            });
            remove.setEnabled(editingPolicy.scopesEditable() && roleScopes.stream()
                    .noneMatch(item -> item.scopeIds().contains(scope.id())));
            editor.add(remove);
            vocabularyEditor.add(Components.panel().header(scope.name()).content(editor).build());
        }
        Button add = Components.button(LocalizationProvider.localize(
                "Add scope", "access_control.add_scope"), event -> {
            vocabulary.add(new ScopeDefinition(UUID.randomUUID().toString(),
                    localize("New scope", "access_control.default_scope"),
                    localize("Record set", "access_control.default_scope_type"), ""));
            markChanged();
            render();
        });
        add.setEnabled(editingPolicy.scopesEditable());
        vocabularyEditor.add(add, recordEditor(Map.of("Scope note", scopeNote),
                editingPolicy.scopesEditable(), updated -> {
                    scopeNote = updated.get("Scope note");
                    return "";
                }));
        Div vocabularySummary = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_VOCABULARY_SUMMARY);
        vocabularySummary.add(table, text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_NOTES, scopeNote));
        content.add(editPanel(localize("Scope definitions", "access_control.scope_definitions"),
                localize("One vocabulary, reusable across roles and user modules.",
                        "access_control.scope_definitions_description"),
                vocabularySummary, vocabularyEditor, editingPolicy.scopesEditable()));
        return content;
    }

    private Component renderScopeAssignments(MutableRoleGroup group, MutableRole role) {
        Div fields = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_SCOPE_ASSIGNMENTS);
        for (ScopeDefinition scope : vocabulary) {
            if (scope.target() == ScopeTarget.USER) {
                continue;
            }
            Select<String> assignment = new Select<>();
            assignment.setLabel(scope.name());
            assignment.setItems("assigned", "not-assigned");
            assignment.setItemLabelGenerator(value -> "assigned".equals(value)
                    ? localize("Assigned", "access_control.assigned")
                    : localize("Not assigned", "access_control.not_assigned"));
            assignment.setValue(roleScopes.stream()
                    .filter(item -> item.roleGroupId().equals(group.id) && item.roleId().equals(role.id))
                    .anyMatch(item -> item.scopeIds().contains(scope.id())) ? "assigned" : "not-assigned");
            assignment.setReadOnly(!editingPolicy.scopesEditable());
            assignment.addValueChangeListener(event -> {
                List<String> ids = new ArrayList<>(roleScopes.stream()
                        .filter(item -> item.roleGroupId().equals(group.id) && item.roleId().equals(role.id))
                        .map(RoleScopes::scopeIds).findFirst().orElse(List.of()));
                ids.remove(scope.id());
                if ("assigned".equals(event.getValue())) {
                    ids.add(scope.id());
                }
                roleScopes.removeIf(item -> item.roleGroupId().equals(group.id) && item.roleId().equals(role.id));
                roleScopes.add(new RoleScopes(group.id, role.id, ids));
                markChanged();
            });
            PathProperty<String> property = PathProperty.create("scope-" + scope.id(), String.class);
            fields.add(formPanel(property).autoLabels(false)
                    .configure(form -> form.bind(property, Input.from(assignment))).build());
        }
        return fields;
    }

    private Component renderPlans() {
        Div content = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_PLANS);
        Div columns = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_COLUMNS);
        Div planSummary = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_PLAN_SUMMARY);
        Div planEditor = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_PLAN_EDITOR);
        ComparisonMatrix table = Components.comparisonMatrix()
                .heading(localize("Plan", "access_control.plan"))
                .column(localize("Base / mo", "access_control.base_per_month"))
                .column(localize("Included", "access_control.included"))
                .column(localize("Per extra seat", "access_control.per_extra_seat"))
                .column(localize("Cap", "access_control.cap"))
                .styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_PLANS_TABLE).build();
        for (Plan plan : plans) {
            table.addRow(plan.name(), money(plan.monthlyBase(), plan.currency()),
                    Integer.toString(plan.includedSeats()), money(plan.extraSeatPrice(), plan.currency()),
                    Integer.toString(plan.seatCap()));
            Map<String, String> values = new LinkedHashMap<>();
            values.put("Plan name", plan.name());
            values.put("Currency", plan.currency());
            values.put("Monthly base", plan.monthlyBase().toPlainString());
            values.put("Included seats", Integer.toString(plan.includedSeats()));
            values.put("Extra seat price", plan.extraSeatPrice() == null ? "" : plan.extraSeatPrice().toPlainString());
            values.put("Seat cap", Integer.toString(plan.seatCap()));
            Div editor = recordEditor(values, editingPolicy.plansEditable(), updated -> {
                if (Currency.getAvailableCurrencies().stream()
                        .noneMatch(currency -> currency.getCurrencyCode().equals(updated.get("Currency")))) {
                    return localize("Enter a recognized ISO currency code.",
                            "access_control.validation_currency");
                }
                if (!decimal(updated.get("Monthly base"))
                        || (!updated.get("Extra seat price").isBlank() && !decimal(updated.get("Extra seat price")))) {
                    return localize("Plan prices must be nonnegative decimal amounts.",
                            "access_control.validation_plan_price");
                }
                String included = updated.get("Included seats");
                String cap = updated.get("Seat cap");
                if (!included.matches("[0-9]{1,9}") || !cap.matches("[0-9]{1,9}")
                        || Integer.parseInt(cap) < 1 || Integer.parseInt(included) > Integer.parseInt(cap)) {
                    return localize("Included seats must be between zero and the positive seat cap.",
                            "access_control.validation_seats");
                }
                plans.replaceAll(item -> item.id().equals(plan.id()) ? new Plan(plan.id(), updated.get("Plan name"),
                        updated.get("Currency"), new BigDecimal(updated.get("Monthly base")),
                        Integer.parseInt(included), updated.get("Extra seat price").isBlank() ? null
                        : new BigDecimal(updated.get("Extra seat price")), Integer.parseInt(cap)) : item);
                return "";
            });
            Button remove = Components.button(LocalizationProvider.localize(
                    "Remove plan", "access_control.remove_plan"), event -> {
                plans.removeIf(item -> item.id().equals(plan.id()));
                recordErrors.remove(editor);
                markChanged();
                render();
            });
            remove.setEnabled(editingPolicy.plansEditable());
            editor.add(remove);
            planEditor.add(Components.panel().header(plan.name()).content(editor).build());
        }
        planSummary.add(table, text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_NOTES, billingNote));
        Button addPlan = Components.button(LocalizationProvider.localize(
                "Add plan", "access_control.add_plan"), event -> {
            plans.add(new Plan(UUID.randomUUID().toString(),
                    localize("New plan", "access_control.default_plan"), "USD", BigDecimal.ZERO, 0, null, 1));
            markChanged();
            render();
        });
        addPlan.setEnabled(editingPolicy.plansEditable());
        planEditor.add(addPlan,
                recordEditor(Map.of("Billing note", billingNote), editingPolicy.plansEditable(), updated -> {
                    billingNote = updated.get("Billing note");
                    return "";
                }));
        Panel planCard = editPanel(localize("Plans", "access_control.plans"),
                localize("Base fee includes a number of seats", "access_control.plans_description"),
                planSummary, planEditor, editingPolicy.plansEditable());
        Div rulesSummary = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_RULES_SUMMARY);
        Div rulesEditor = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_RULES_EDITOR);
        for (SeatRule rule : seatRules) {
            Div item = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_RULE);
            item.add(text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ROLE_NAME, rule.title()),
                    text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_NOTES, rule.description()));
            Map<String, String> values = new LinkedHashMap<>();
            values.put("Rule title", rule.title());
            values.put("Rule description", rule.description());
            Div editor = recordEditor(values, editingPolicy.seatRulesEditable(), updated -> {
                seatRules.replaceAll(candidate -> candidate.id().equals(rule.id())
                        ? new SeatRule(rule.id(), updated.get("Rule title"), updated.get("Rule description")) : candidate);
                return "";
            });
            Button remove = Components.button(LocalizationProvider.localize(
                    "Remove rule", "access_control.remove_rule"), event -> {
                seatRules.removeIf(candidate -> candidate.id().equals(rule.id()));
                recordErrors.remove(editor);
                markChanged();
                render();
            });
            remove.setEnabled(editingPolicy.seatRulesEditable());
            editor.add(remove);
            rulesEditor.add(Components.panel().header(rule.title()).content(editor).build());
            rulesSummary.add(item);
        }
        Button addRule = Components.button(LocalizationProvider.localize(
                "Add seat rule", "access_control.add_seat_rule"), event -> {
            seatRules.add(new SeatRule(UUID.randomUUID().toString(),
                    localize("New rule", "access_control.default_rule"), ""));
            markChanged();
            render();
        });
        addRule.setEnabled(editingPolicy.seatRulesEditable());
        rulesEditor.add(addRule,
                recordEditor(Map.of("Plan notice", planNotice), editingPolicy.seatRulesEditable(), updated -> {
                    planNotice = updated.get("Plan notice");
                    return "";
                }));
        columns.add(planCard, editPanel(localize("Seat lifecycle", "access_control.seat_lifecycle"),
                localize("When a seat is held and released", "access_control.seat_lifecycle_description"),
                rulesSummary, rulesEditor, editingPolicy.seatRulesEditable()));
        content.add(columns);
        if (!planNotice.isBlank()) {
            content.add(Components.alert(Alert.Variant.INFO)
                    .title(localize("Plan notice", "access_control.plan_notice"))
                    .description(planNotice).build());
        }
        return content;
    }

    private static boolean decimal(String value) {
        return value.matches("[0-9]{1,12}(\\.[0-9]{1,4})?");
    }

    private static String money(BigDecimal amount, String currency) {
        return amount == null ? "\u2014"
                : UIUtils.formatMoney(amount, currency);
    }

    /** Valid edits stage immediately; invalid text remains visible and blocks Save without corrupting the model. */
    private Div recordEditor(Map<String, String> values, boolean editable,
                             Function<Map<String, String>, String> apply) {
        Div editor = block(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_RECORD_EDITOR);
        Map<String, TextField> fields = new LinkedHashMap<>();
        List<PathProperty<String>> properties = new ArrayList<>();
        values.forEach((label, value) -> {
            PathProperty<String> property = PathProperty.create("field-" + properties.size(), String.class);
            properties.add(property);
            TextField field = new TextField(recordFieldLabel(label));
            field.setValue(value);
            field.setReadOnly(!editable);
            field.setValueChangeMode(ValueChangeMode.EAGER);
            fields.put(label, field);
        });
        EntityFormPanel<?> panel = formPanel(properties.toArray(Property<?>[]::new)).configure(form -> {
            int index = 0;
            for (TextField field : fields.values()) {
                form.bind(properties.get(index++), Input.from(field));
            }
        }).build();
        Span error = text(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_VALIDATION, "");
        error.getElement().setAttribute("role", "alert");
        error.setVisible(false);
        Runnable stage = () -> {
            Map<String, String> updated = new LinkedHashMap<>();
            fields.forEach((label, field) -> updated.put(label, field.getValue().trim()));
            String problem = updated.entrySet().stream()
                    .filter(entry -> (entry.getKey().endsWith("name") || entry.getKey().endsWith("title")
                            || entry.getKey().equals("Scope type")) && entry.getValue().isBlank())
                    .map(entry -> localize("{0} is required.", "access_control.validation_field_required",
                            recordFieldLabel(entry.getKey())))
                    .findFirst().orElse("");
            if (problem.isEmpty()) {
                problem = apply.apply(updated);
            }
            if (!problem.isEmpty()) {
                error.setText(problem);
                error.setVisible(true);
                recordErrors.put(editor, problem);
                markChanged();
                return;
            }
            recordErrors.remove(editor);
            error.setVisible(false);
            markChanged();
        };
        fields.values().forEach(field -> field.addValueChangeListener(event -> stage.run()));
        editor.add(panel, error);
        return editor;
    }

    private static EntityFormPanel.PropertyBuilder formPanel(Property<?>... properties) {
        return Components.entityFormPanel(properties)
                .noFooter()
                .autoRequiredIndicators(false)
                .initializer((FormLayout layout) -> layout.setResponsiveSteps(
                        new FormLayout.ResponsiveStep("0", 1),
                        new FormLayout.ResponsiveStep("480px", 2)));
    }

    private void renderActions() {
        validationMessage = Components.span().styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_VALIDATION).hidden().build();
        validationMessage.getElement().setAttribute("role", "alert");
        cancelButton = Components.button()
                .text(LocalizationProvider.localize("Cancel", "access_control.cancel"))
                .styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_CANCEL)
                .onClick(event -> cancel()).build();
        saveButton = Components.button()
                .text(LocalizationProvider.localize("Save changes", "access_control.save"))
                .primary()
                .styleName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_SAVE).onClick(event -> save()).build();
        StickyActionBar bar = new StickyActionBar();
        bar.addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_ACTIONS);
        bar.add(validationMessage);
        bar.addAction(cancelButton, saveButton);
        add(bar);
    }

    private TextField requiredTextField(String label, String value, ValueUpdater updater) {
        TextField field = textField(label, value, updater);
        field.setRequired(true);
        field.setErrorMessage(localize("{0} is required.", "access_control.validation_field_required", label));
        requiredFields.add(field);
        return field;
    }

    private TextField textField(String label, String value, ValueUpdater updater) {
        TextField field = new TextField(label);
        field.setValue(value);
        field.setValueChangeMode(ValueChangeMode.EAGER);
        field.addValueChangeListener(event -> {
            updater.update(event.getValue());
            field.setInvalid(false);
            markChanged();
        });
        return field;
    }

    private TextArea textArea(String label, String value, ValueUpdater updater) {
        TextArea field = new TextArea(label);
        field.setValue(value);
        field.addValueChangeListener(event -> {
            updater.update(event.getValue());
            markChanged();
        });
        return field;
    }

    private List<MutablePermissionMatrix> matricesFor(String roleGroupId) {
        return matrices.stream().filter(matrix -> matrix.roleGroupId.equals(roleGroupId)).toList();
    }

    private Action findAction(String key) {
        return actions == null ? null : actions.stream().filter(action -> action.key().equals(key))
                .findFirst().orElse(null);
    }

    private boolean canRemoveGroup(MutableRoleGroup group) {
        return editingPolicy.rolesEditable() && editingPolicy.matricesEditable()
                && group.roles.stream().noneMatch(role -> editingPolicy.protectedRoleIds().contains(role.id))
                && matricesFor(group.id).stream().allMatch(this::canRemoveMatrix);
    }

    private boolean canRemoveMatrix(MutablePermissionMatrix matrix) {
        return editingPolicy.capabilitiesEditable() && matrix.capabilities.stream()
                .noneMatch(capability -> editingPolicy.protectedCapabilityIds().contains(capability.id));
    }

    private void markChanged() {
        dirty = true;
        if (validationMessage != null) {
            validationMessage.setVisible(false);
        }
        updateActions();
    }

    private void updateActions() {
        if (saveButton != null) {
            saveButton.setEnabled(dirty);
            cancelButton.setEnabled(dirty);
        }
        if (policyHeader != null) {
            policyHeader.setTags(text(dirty ? "scoped" : "full", dirty
                    ? localize("Unsaved changes", "access_control.unsaved_changes")
                    : localize("Saved policy", "access_control.saved_policy")));
        }
    }

    private void cancel() {
        recordErrors.clear();
        loadDraft(savedDefinition);
        render();
        fireEvent(new CancelEvent(this));
    }

    private void save() {
        if (!dirty) {
            return;
        }
        if (!recordErrors.isEmpty()) {
            showError(String.join(" ", recordErrors.values()));
            return;
        }
        TextField firstInvalid = null;
        for (TextField field : requiredFields) {
            boolean invalid = field.isEnabled() && field.getValue().isBlank();
            field.setInvalid(invalid);
            if (invalid && firstInvalid == null) {
                firstInvalid = field;
            }
        }
        if (firstInvalid != null) {
            // Reveal invalid fields even when their capability was filtered out.
            if (matrices.stream().anyMatch(matrix -> !matrix.search.isEmpty() || !matrix.categoryFilter.isEmpty())) {
                matrices.forEach(matrix -> {
                    matrix.search = "";
                    matrix.categoryFilter = "";
                });
                render();
                save();
                return;
            }
            validationMessage.setText(LocalizationProvider.localize(
                    "Complete the required fields before saving.", "access_control.validation_required"));
            validationMessage.setVisible(true);
            Component ancestor = firstInvalid;
            while (ancestor.getParent().isPresent()) {
                ancestor = ancestor.getParent().orElseThrow();
                if (ancestor.getClassNames().contains(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_EDIT_BODY)) {
                    ancestor.setVisible(true);
                }
            }
            firstInvalid.focus();
            return;
        }
        List<String> problems = validateDraft();
        if (problems.isEmpty()) {
            problems.addAll(validateEditingPolicy(toDefinition()));
        }
        if (!problems.isEmpty()) {
            showError(String.join(" ", problems));
            return;
        }
        Definition updated = toDefinition();
        if (saveHandler == null) {
            showError(localize("No save handler is configured. Changes have not been saved.",
                    "access_control.validation_no_save_handler"));
            return;
        }
        SaveResult result = Objects.requireNonNull(
                saveHandler.apply(new SaveRequest(savedDefinition, updated, version)), "save result");
        if (!result.accepted()) {
            showError(result.error());
            return;
        }
        savedDefinition = updated;
        version = result.version();
        loadDraft(updated);
        render();
        fireEvent(new SaveEvent(this, updated));
    }

    private void showError(String message) {
        validationMessage.setText(message);
        validationMessage.setVisible(true);
    }

    private List<String> validateDraft() {
        List<String> problems = new ArrayList<>();
        for (MutableRoleGroup group : roleGroups) {
            for (MutableRole role : group.roles) {
                if (role.rank != null && role.rank < 1) {
                    problems.add(localize("Rank must be positive for {0}.",
                            "access_control.validation_rank", role.name));
                }
            }
        }
        if (actions != null && problems.isEmpty()) {
            problems.addAll(validateBindings(toDefinition(), actions));
        }
        return problems;
    }

    /**
     * Validates action bindings independently of the UI for reuse at the application's save boundary.
     * Does not authorize the caller or evaluate scope rules.
     */
    public static List<String> validateBindings(Definition definition, List<Action> actions) {
        Objects.requireNonNull(definition, "definition");
        Map<String, Action> catalog = new LinkedHashMap<>();
        for (Action action : List.copyOf(actions)) {
            if (catalog.putIfAbsent(action.key(), action) != null) {
                throw new IllegalArgumentException("Duplicate action key: " + action.key());
            }
        }
        List<String> problems = new ArrayList<>();
        for (PermissionMatrix matrix : definition.permissionMatrices()) {
            Set<String> bindings = new LinkedHashSet<>();
            for (Capability capability : matrix.capabilities()) {
                Action action = catalog.get(capability.actionKey());
                if (action == null) {
                    problems.add(localize("Select a recognized application action for {0}.",
                            "access_control.validation_action", capability.name()));
                    continue;
                }
                if (!bindings.add(action.key())) {
                    problems.add(localize("An action can be bound only once in a matrix: {0}.",
                            "access_control.validation_action_unique", action.key()));
                }
                for (Grant grant : capability.grants().values()) {
                    if (grant.kind() == GrantKind.SCOPED && action.scopes().stream()
                            .noneMatch(scope -> scope.id().equals(grant.scopeId()))) {
                        problems.add(localize("Select a supported scope for {0}.",
                                "access_control.validation_supported_scope", capability.name()));
                    }
                }
            }
        }
        return List.copyOf(problems);
    }

    private List<String> validateEditingPolicy(Definition updated) {
        List<String> problems = new ArrayList<>();
        Foundation previous = savedDefinition.foundation();
        Foundation foundation = updated.foundation();
        if (!editingPolicy.scopesEditable() && (!previous.vocabulary().equals(foundation.vocabulary())
                || !previous.roleScopes().equals(foundation.roleScopes())
                || !previous.scopeNote().equals(foundation.scopeNote()))) {
            problems.add(localize("Scope vocabulary and role scopes are not editable.",
                    "access_control.validation_scopes_locked"));
        }
        if (!editingPolicy.plansEditable() && (!previous.plans().equals(foundation.plans())
                || !previous.billingNote().equals(foundation.billingNote()))) {
            problems.add(localize("Plans are not editable.", "access_control.validation_plans_locked"));
        }
        if (!editingPolicy.seatRulesEditable() && (!previous.seatRules().equals(foundation.seatRules())
                || !previous.planNotice().equals(foundation.planNotice()))) {
            problems.add(localize("Seat rules are not editable.", "access_control.validation_seat_rules_locked"));
        }
        if (!editingPolicy.roleGroupsEditable() && !savedDefinition.roleGroups().stream()
                .map(group -> new RoleGroup(group.id(), group.name(), group.description(), List.of())).toList()
                .equals(updated.roleGroups().stream()
                        .map(group -> new RoleGroup(group.id(), group.name(), group.description(), List.of()))
                        .toList())) {
            problems.add(localize("Role groups are not editable.", "access_control.validation_role_groups_locked"));
        }
        if (!editingPolicy.matricesEditable() && !savedDefinition.permissionMatrices().stream()
                .map(matrix -> new PermissionMatrix(matrix.id(), matrix.roleGroupId(),
                        matrix.title(), matrix.description(), List.of())).toList()
                .equals(updated.permissionMatrices().stream()
                        .map(matrix -> new PermissionMatrix(matrix.id(), matrix.roleGroupId(),
                                matrix.title(), matrix.description(), List.of())).toList())) {
            problems.add(localize("Capability matrices are not editable.",
                    "access_control.validation_matrices_locked"));
        }
        Set<String> groupIds = new LinkedHashSet<>();
        savedDefinition.roleGroups().forEach(group -> groupIds.add(group.id()));
        updated.roleGroups().forEach(group -> groupIds.add(group.id()));
        for (String id : groupIds) {
            List<Role> previousRoles = savedDefinition.roleGroups().stream().filter(group -> group.id().equals(id))
                    .flatMap(group -> group.roles().stream()).toList();
            List<Role> updatedRoles = updated.roleGroups().stream().filter(group -> group.id().equals(id))
                    .flatMap(group -> group.roles().stream()).toList();
            if (!editingPolicy.rolesEditable() && !previousRoles.equals(updatedRoles)) {
                problems.add(localize("Roles are not editable.", "access_control.validation_roles_locked"));
            }
            for (Role role : previousRoles) {
                if (editingPolicy.protectedRoleIds().contains(role.id()) && !updatedRoles.contains(role)) {
                    problems.add(localize("Protected role cannot be changed or deleted: {0}.",
                            "access_control.validation_protected_role", role.name()));
                }
            }
        }
        Set<String> matrixIds = new LinkedHashSet<>();
        savedDefinition.permissionMatrices().forEach(matrix -> matrixIds.add(matrix.id()));
        updated.permissionMatrices().forEach(matrix -> matrixIds.add(matrix.id()));
        for (String id : matrixIds) {
            List<Capability> previousCapabilities = savedDefinition.permissionMatrices().stream()
                    .filter(matrix -> matrix.id().equals(id)).flatMap(matrix -> matrix.capabilities().stream()).toList();
            List<Capability> updatedCapabilities = updated.permissionMatrices().stream()
                    .filter(matrix -> matrix.id().equals(id)).flatMap(matrix -> matrix.capabilities().stream()).toList();
            if (!editingPolicy.capabilitiesEditable() && !previousCapabilities.stream()
                    .map(AccessControlEditor::metadata).toList().equals(updatedCapabilities.stream()
                            .map(AccessControlEditor::metadata).toList())) {
                problems.add(localize("Capabilities are not editable.",
                        "access_control.validation_capabilities_locked"));
            }
            for (Capability capability : previousCapabilities) {
                Capability replacement = updatedCapabilities.stream()
                        .filter(item -> item.id().equals(capability.id())).findFirst().orElse(null);
                if (editingPolicy.protectedCapabilityIds().contains(capability.id())
                        && (replacement == null || !metadata(capability).equals(metadata(replacement)))) {
                    problems.add(localize("Protected capability cannot be changed or deleted: {0}.",
                            "access_control.validation_protected_capability", capability.name()));
                }
                if (!editingPolicy.grantsEditable() && replacement != null) {
                    capability.grants().forEach((roleId, grant) -> {
                        if (replacement.grants().containsKey(roleId)
                                && !grant.equals(replacement.grants().get(roleId))) {
                            problems.add(localize("Grants are not editable.",
                                    "access_control.validation_grants_locked"));
                        }
                    });
                }
            }
        }
        return problems;
    }

    private static Capability metadata(Capability capability) {
        return new Capability(capability.id(), capability.category(), capability.name(), capability.description(),
                Map.of(), capability.actionKey());
    }

    private Definition toDefinition() {
        List<RoleGroup> groups = roleGroups.stream().map(MutableRoleGroup::toRecord).toList();
        List<PermissionMatrix> updatedMatrices = matrices.stream().map(MutablePermissionMatrix::toRecord).toList();
        return new Definition(savedDefinition.title(), savedDefinition.description(), groups, updatedMatrices,
                new Foundation(vocabulary, roleScopes, plans, seatRules, scopeNote, billingNote, planNotice));
    }

    private static String required(String value, String name) {
        Objects.requireNonNull(value, name);
        return value;
    }

    public enum GrantKind {
        FULL("Full"),
        SCOPED("Scoped"),
        NONE("No access");

        private final String label;

        GrantKind(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** A scope's ID is interpreted by the application, never by its display name. */
    public record Scope(String id, String name) {
        public Scope {
            id = nonBlank(id, "scope id");
            name = nonBlank(name, "scope name");
        }
    }

    /** An executable permission supplied by the consuming application. */
    public record Action(String key, String name, List<Scope> scopes) {
        public Action {
            key = nonBlank(key, "action key");
            name = nonBlank(name, "action name");
            scopes = List.copyOf(scopes);
            Set<String> ids = new LinkedHashSet<>();
            for (Scope scope : scopes) {
                if (!ids.add(scope.id())) {
                    throw new IllegalArgumentException("Duplicate scope id: " + scope.id());
                }
            }
        }
    }

    /**
     * Protected roles cannot be edited or deleted. Protected capabilities retain their metadata and binding;
     * their grants remain editable if grantsEditable is true. These are UI restrictions, not authorization.
     */
    public record EditingPolicy(boolean roleGroupsEditable, boolean rolesEditable, boolean matricesEditable,
                                boolean capabilitiesEditable, boolean grantsEditable,
                                Set<String> protectedRoleIds, Set<String> protectedCapabilityIds,
                                boolean scopesEditable, boolean plansEditable, boolean seatRulesEditable) {
        public EditingPolicy(boolean roleGroupsEditable, boolean rolesEditable, boolean matricesEditable,
                             boolean capabilitiesEditable, boolean grantsEditable,
                             Set<String> protectedRoleIds, Set<String> protectedCapabilityIds) {
            this(roleGroupsEditable, rolesEditable, matricesEditable, capabilitiesEditable, grantsEditable,
                    protectedRoleIds, protectedCapabilityIds, roleGroupsEditable, roleGroupsEditable,
                    roleGroupsEditable);
        }
        public EditingPolicy {
            protectedRoleIds = Set.copyOf(protectedRoleIds);
            protectedCapabilityIds = Set.copyOf(protectedCapabilityIds);
        }

        public static EditingPolicy fullAuthoring() {
            return new EditingPolicy(true, true, true, true, true, Set.of(), Set.of());
        }

        public static EditingPolicy grantsOnly() {
            return new EditingPolicy(false, false, false, false, true, Set.of(), Set.of());
        }
    }

    /** The handler must atomically compare expectedVersion and persist the definition in the authorized tenant. */
    public record SaveRequest(Definition previousDefinition, Definition definition, String expectedVersion) {
        public SaveRequest {
            Objects.requireNonNull(previousDefinition, "previousDefinition");
            Objects.requireNonNull(definition, "definition");
            Objects.requireNonNull(expectedVersion, "expectedVersion");
        }
    }

    public record SaveResult(boolean accepted, String version, String error) {
        public SaveResult {
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(error, "error");
            if (accepted && !error.isEmpty()) {
                throw new IllegalArgumentException("An accepted save cannot have an error");
            }
            if (!accepted) {
                nonBlank(error, "rejection message");
            }
        }

        public static SaveResult saved(String version) {
            return new SaveResult(true, version, "");
        }

        public static SaveResult rejected(String message) {
            return new SaveResult(false, "", message);
        }
    }

    private static String nonBlank(String value, String name) {
        required(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    public record Grant(String label, GrantKind kind, String scopeId) {
        public Grant {
            label = required(label, "label");
            Objects.requireNonNull(kind, "kind");
            scopeId = required(scopeId, "scopeId");
            if (kind != GrantKind.SCOPED && !scopeId.isEmpty()) {
                throw new IllegalArgumentException("Only a scoped grant can have a scope id");
            }
        }

        public Grant(String label, GrantKind kind) {
            this(label, kind, "");
        }

        public static Grant full() {
            return new Grant(GrantKind.FULL.label(), GrantKind.FULL);
        }

        public static Grant scoped(String label) {
            return new Grant(label, GrantKind.SCOPED);
        }

        public static Grant scoped(String scopeId, String label) {
            return new Grant(label, GrantKind.SCOPED, nonBlank(scopeId, "scopeId"));
        }

        public static Grant none() {
            return new Grant(GrantKind.NONE.label(), GrantKind.NONE);
        }
    }

    public record Role(String id, String name, String description, Integer rank) {
        public Role {
            id = nonBlank(id, "id");
            name = required(name, "name");
            description = required(description, "description");
            if (rank != null && rank < 1) {
                throw new IllegalArgumentException("rank must be positive");
            }
        }
    }

    public record RoleGroup(String id, String name, String description, List<Role> roles) {
        public RoleGroup {
            id = nonBlank(id, "id");
            name = required(name, "name");
            description = required(description, "description");
            roles = List.copyOf(Objects.requireNonNull(roles, "roles"));
            Set<String> roleIds = new LinkedHashSet<>();
            for (Role role : roles) {
                if (!roleIds.add(role.id())) {
                    throw new IllegalArgumentException("Duplicate role id: " + role.id());
                }
            }
        }
    }

    public record Capability(String id, String category, String name, String description, Map<String, Grant> grants,
                             String actionKey) {
        public Capability {
            id = nonBlank(id, "id");
            actionKey = required(actionKey, "actionKey");
            category = required(category, "category");
            name = required(name, "name");
            description = required(description, "description");
            Objects.requireNonNull(grants, "grants");
            grants.forEach((roleId, grant) -> {
                required(roleId, "grant role id");
                Objects.requireNonNull(grant, "grant");
            });
            grants = Collections.unmodifiableMap(new LinkedHashMap<>(grants));
        }

        /** Creates an unbound capability for document-authoring mode. */
        public Capability(String id, String category, String name, String description, Map<String, Grant> grants) {
            this(id, category, name, description, grants, "");
        }
    }

    public record PermissionMatrix(String id, String roleGroupId, String title, String description,
                                   List<Capability> capabilities) {
        public PermissionMatrix {
            id = nonBlank(id, "id");
            roleGroupId = required(roleGroupId, "roleGroupId");
            title = required(title, "title");
            description = required(description, "description");
            capabilities = List.copyOf(Objects.requireNonNull(capabilities, "capabilities"));
        }
    }

    public enum ScopeTarget { ROLE, USER }

    public record ScopeDefinition(String id, String name, String type, String description, ScopeTarget target) {
        public ScopeDefinition(String id, String name, String type, String description) {
            this(id, name, type, description, ScopeTarget.ROLE);
        }

        public ScopeDefinition {
            id = nonBlank(id, "scope id");
            name = nonBlank(name, "scope name");
            type = nonBlank(type, "scope type");
            description = required(description, "scope description");
            Objects.requireNonNull(target, "target");
        }
    }

    /** Descriptive role scope chips; these never replace executable per-action grants. */
    public record RoleScopes(String roleGroupId, String roleId, List<String> scopeIds) {
        public RoleScopes {
            roleGroupId = nonBlank(roleGroupId, "role group id");
            roleId = nonBlank(roleId, "role id");
            scopeIds = List.copyOf(scopeIds);
            if (new LinkedHashSet<>(scopeIds).size() != scopeIds.size()) {
                throw new IllegalArgumentException("Duplicate role scope");
            }
        }
    }

    public record Plan(String id, String name, String currency, BigDecimal monthlyBase,
                       int includedSeats, BigDecimal extraSeatPrice, int seatCap) {
        public Plan {
            id = nonBlank(id, "plan id");
            name = nonBlank(name, "plan name");
            currency = Currency.getInstance(nonBlank(currency, "currency")).getCurrencyCode();
            Objects.requireNonNull(monthlyBase, "monthlyBase");
            if (monthlyBase.signum() < 0 || (extraSeatPrice != null && extraSeatPrice.signum() < 0)) {
                throw new IllegalArgumentException("Plan prices cannot be negative");
            }
            if (seatCap < 1 || includedSeats < 0 || includedSeats > seatCap) {
                throw new IllegalArgumentException("Included seats must be between zero and the positive seat cap");
            }
        }
    }

    /** Stable rule ID plus application-authored policy prose; not a billing/rules engine. */
    public record SeatRule(String id, String title, String description) {
        public SeatRule {
            id = nonBlank(id, "rule id");
            title = nonBlank(title, "rule title");
            description = required(description, "rule description");
        }
    }

    public record Foundation(List<ScopeDefinition> vocabulary, List<RoleScopes> roleScopes,
                             List<Plan> plans, List<SeatRule> seatRules,
                             String scopeNote, String billingNote, String planNotice) {
        public Foundation {
            vocabulary = List.copyOf(vocabulary);
            roleScopes = List.copyOf(roleScopes);
            plans = List.copyOf(plans);
            seatRules = List.copyOf(seatRules);
            scopeNote = required(scopeNote, "scopeNote");
            billingNote = required(billingNote, "billingNote");
            planNotice = required(planNotice, "planNotice");
            uniqueIds(vocabulary.stream().map(ScopeDefinition::id).toList(), "scope");
            uniqueIds(plans.stream().map(Plan::id).toList(), "plan");
            uniqueIds(seatRules.stream().map(SeatRule::id).toList(), "seat rule");
            uniqueIds(roleScopes.stream().map(item -> List.of(item.roleGroupId(), item.roleId())).toList(),
                    "role scope assignment");
        }

        public static Foundation empty() {
            return new Foundation(List.of(), List.of(), List.of(), List.of(), "", "", "");
        }
    }

    private static void uniqueIds(List<?> ids, String type) {
        if (new LinkedHashSet<>(ids).size() != ids.size()) {
            throw new IllegalArgumentException("Duplicate " + type + " id");
        }
    }

    public record Definition(String title, String description, List<RoleGroup> roleGroups,
                             List<PermissionMatrix> permissionMatrices, Foundation foundation) {
        public Definition(String title, String description, List<RoleGroup> roleGroups,
                          List<PermissionMatrix> permissionMatrices) {
            this(title, description, roleGroups, permissionMatrices, Foundation.empty());
        }

        public Definition {
            title = required(title, "title");
            description = required(description, "description");
            roleGroups = List.copyOf(Objects.requireNonNull(roleGroups, "roleGroups"));
            permissionMatrices = List.copyOf(Objects.requireNonNull(permissionMatrices, "permissionMatrices"));
            Objects.requireNonNull(foundation, "foundation");
            Set<String> scopeIds = new LinkedHashSet<>();
            foundation.vocabulary().stream().filter(scope -> scope.target() == ScopeTarget.ROLE)
                    .forEach(scope -> scopeIds.add(scope.id()));
            for (RoleScopes assignment : foundation.roleScopes()) {
                boolean knownRole = roleGroups.stream().filter(group -> group.id().equals(assignment.roleGroupId()))
                        .flatMap(group -> group.roles().stream())
                        .anyMatch(role -> role.id().equals(assignment.roleId()));
                if (!knownRole || !scopeIds.containsAll(assignment.scopeIds())) {
                    throw new IllegalArgumentException("Unknown role or scope in role scope assignment");
                }
            }

            Set<String> groupIds = new LinkedHashSet<>();
            for (RoleGroup group : roleGroups) {
                if (!groupIds.add(group.id())) {
                    throw new IllegalArgumentException("Duplicate role group id: " + group.id());
                }
            }
            Set<String> matrixIds = new LinkedHashSet<>();
            for (PermissionMatrix matrix : permissionMatrices) {
                if (!matrixIds.add(matrix.id())) {
                    throw new IllegalArgumentException("Duplicate permission matrix id: " + matrix.id());
                }
                RoleGroup group = roleGroups.stream()
                        .filter(candidate -> candidate.id().equals(matrix.roleGroupId()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Unknown role group for matrix: " + matrix.roleGroupId()));
                Set<String> roleIds = new LinkedHashSet<>();
                group.roles().forEach(role -> roleIds.add(role.id()));
                Set<String> capabilityIds = new LinkedHashSet<>();
                for (Capability capability : matrix.capabilities()) {
                    if (!capabilityIds.add(capability.id())) {
                        throw new IllegalArgumentException("Duplicate capability id: " + capability.id());
                    }
                    if (!capability.grants().keySet().equals(roleIds)) {
                        throw new IllegalArgumentException("Capability '" + capability.name()
                                + "' must define exactly one grant for each role in group '" + group.name() + "'");
                    }
                }
            }
        }
    }

    public static class SaveEvent extends ComponentEvent<AccessControlEditor> {
        private final Definition definition;

        protected SaveEvent(AccessControlEditor source, Definition definition) {
            super(source, false);
            this.definition = definition;
        }

        public Definition getDefinition() {
            return definition;
        }
    }

    public static class CancelEvent extends ComponentEvent<AccessControlEditor> {
        protected CancelEvent(AccessControlEditor source) {
            super(source, false);
        }
    }

    @FunctionalInterface
    private interface ValueUpdater {
        void update(String value);
    }

    private static final class MutableRoleGroup {
        private final String id;
        private String name;
        private String description;
        private final List<MutableRole> roles;

        private MutableRoleGroup(RoleGroup group) {
            this(group.id(), group.name(), group.description(),
                    group.roles().stream().map(MutableRole::new).toList());
        }

        private MutableRoleGroup(String id, String name, String description, List<MutableRole> roles) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.roles = new ArrayList<>(roles);
        }

        private RoleGroup toRecord() {
            return new RoleGroup(id, name, description, roles.stream().map(MutableRole::toRecord).toList());
        }
    }

    private static final class MutableRole {
        private final String id;
        private String name;
        private String description;
        private Integer rank;

        private MutableRole(Role role) {
            this(role.id(), role.name(), role.description(), role.rank());
        }

        private MutableRole(String id, String name, String description, Integer rank) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.rank = rank;
        }

        private Role toRecord() {
            return new Role(id, name, description, rank);
        }
    }

    private static final class MutableGrant {
        private String label;
        private GrantKind kind;
        private String scopeId;

        private MutableGrant(Grant grant) {
            label = grant.label();
            kind = grant.kind();
            scopeId = grant.scopeId();
        }

        private Grant toRecord() {
            return new Grant(label, kind, kind == GrantKind.SCOPED ? scopeId : "");
        }
    }

    private static final class MutableCapability {
        private final String id;
        private String category;
        private String name;
        private String description;
        private String actionKey = "";
        private final Map<String, MutableGrant> grants = new LinkedHashMap<>();

        private MutableCapability(Capability capability) {
            this(capability.id(), capability.category(), capability.name(), capability.description(),
                    capability.grants().entrySet().stream().collect(LinkedHashMap::new,
                            (map, entry) -> map.put(entry.getKey(), new MutableGrant(entry.getValue())),
                            LinkedHashMap::putAll));
            actionKey = capability.actionKey();
        }

        private MutableCapability(String id, String category, String name, String description,
                                  Map<String, MutableGrant> grants) {
            this.id = id;
            this.category = category;
            this.name = name;
            this.description = description;
            this.grants.putAll(grants);
        }

        private Capability toRecord() {
            Map<String, Grant> currentGrants = new LinkedHashMap<>();
            grants.forEach((roleId, grant) -> currentGrants.put(roleId, grant.toRecord()));
            return new Capability(id, category, name, description, currentGrants, actionKey);
        }
    }

    private static final class MutablePermissionMatrix {
        private final String id;
        private final String roleGroupId;
        private String title;
        private String description;
        private final List<MutableCapability> capabilities;
        private String search = "";
        private String categoryFilter = "";

        private MutablePermissionMatrix(PermissionMatrix matrix) {
            id = matrix.id();
            roleGroupId = matrix.roleGroupId();
            title = matrix.title();
            description = matrix.description();
            capabilities = new ArrayList<>(matrix.capabilities().stream().map(MutableCapability::new).toList());
        }

        private MutablePermissionMatrix(String id, String roleGroupId, String title, String description,
                                        List<MutableCapability> capabilities) {
            this.id = id;
            this.roleGroupId = roleGroupId;
            this.title = title;
            this.description = description;
            this.capabilities = new ArrayList<>(capabilities);
        }

        private PermissionMatrix toRecord() {
            return new PermissionMatrix(id, roleGroupId, title, description,
                    capabilities.stream().map(MutableCapability::toRecord).toList());
        }
    }
}
