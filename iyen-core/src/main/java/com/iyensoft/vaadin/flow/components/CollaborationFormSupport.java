package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.collaboration.SignalCollaborationAvatarGroup;
import com.iyensoft.vaadin.flow.components.collaboration.SignalTopics;
import com.iyensoft.vaadin.flow.components.collaboration.UserInfo;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.avatar.AvatarGroup;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;
import com.vaadin.flow.signals.shared.SharedMapSignal;
import com.vaadin.flow.signals.shared.SharedValueSignal;

import java.io.Serial;
import java.io.Serializable;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Adds opt-in real-time collaboration to any Vaadin form using Vaadin Signals.
 *
 * <h3>Architecture — local binder + shared field signals</h3>
 * <ul>
 *   <li>{@code localBinder} ({@link BeanValidationBinder}) is always active and
 *       remains the single source for local validation and bean writes.</li>
 *   <li>Each bound field can be mirrored to a topic-scoped
 *       {@link SharedValueSignal} when {@link #enable()} is called.</li>
 *   <li>A shared avatar-presence map tracks which users currently have the
 *       same topic open.</li>
 *   <li>A shared invitation map lets other sessions know when somebody
 *       starts collaborating on the same topic.</li>
 * </ul>
 *
 * <h3>First-user-wins topic semantics</h3>
 * <p>When collaboration is enabled for a topic, the first session seeds each
 * field signal with its current draft value. Later joiners adopt the existing
 * shared value instead of overwriting it. This preserves the original
 * Collaboration Binder contract while removing the dependency on
 * Collaboration Kit.
 *
 * <h3>Signals integration</h3>
 * <ul>
 *   <li>The toggle button state is driven by an internal
 *       {@code ValueSignal<Boolean>} via {@code Signal.effect(owner, runnable)}.</li>
 *   <li>{@link #enabledSignal()} exposes that signal so external components
 *       can react without adding explicit listeners.</li>
 *   <li>{@link #onCollaborationStarted(Component, Consumer)} subscribes to a
 *       shared invitation map and fires when another user enables
 *       collaboration on the same topic.</li>
 * </ul>
 *
 * @param <T> the bean type managed by the binder
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class CollaborationFormSupport<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Applied to the toggle button while collaboration is active. */
    public static final String CLASS_ACTIVE = "collab-form--active";
    /** Applied to the toggle button while collaboration is inactive. */
    public static final String CLASS_INACTIVE = "collab-form--inactive";

    private static final Pattern CAMEL_SPLIT =
            Pattern.compile("(?<=[a-z])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");

    private final Class<T> beanType;
    private final UserInfo localUser;
    private final BeanValidationBinder<T> localBinder;
    private final SignalCollaborationAvatarGroup avatarGroup;
    private final Button toggleBtn;
    private final ValueSignal<Boolean> enabledSignal = new ValueSignal<>(false);

    private final Map<String, Class<?>> beanPropertyTypes = new LinkedHashMap<>();
    private final Map<String, BoundField> boundFields = new LinkedHashMap<>();
    private final List<InvitationSubscription> invitationSubscriptions = new ArrayList<>();

    private String topicId;
    private SerializableSupplier<T> beanSupplier;

    private CollaborationFormSupport(Class<T> beanType, UserInfo localUser) {
        this.beanType = beanType;
        this.localUser = localUser;
        this.localBinder = new BeanValidationBinder<>(beanType);
        this.avatarGroup = new SignalCollaborationAvatarGroup(localUser, null);
        this.avatarGroup.setVisible(false);
        this.toggleBtn = buildToggleButton();

        for (Field field : resolveFields(beanType)) {
            beanPropertyTypes.putIfAbsent(field.getName(), field.getType());
        }
    }

    /**
     * Creates a {@code CollaborationFormSupport} for the given bean class.
     *
     * @param beanType  the bean class (not null)
     * @param localUser information about the currently logged-in user (not null)
     */
    public static <T> CollaborationFormSupport<T> of(Class<T> beanType, UserInfo localUser) {
        if (beanType == null) throw new IllegalArgumentException("beanType must not be null");
        if (localUser == null) throw new IllegalArgumentException("localUser must not be null");
        return new CollaborationFormSupport<>(beanType, localUser);
    }

    public FormLayout generateFormLayout(String... excludeFields) {
        return generateFormLayout(null, excludeFields);
    }

    public FormLayout generateFormLayout(Consumer<FormLayout> configurator,
                                         String... excludeFields) {
        var form = new FormLayout();
        var exclude = excludeFields.length > 0 ? Set.of(excludeFields) : Set.<String>of();

        for (Field field : resolveFields(beanType)) {
            if (exclude.contains(field.getName())) continue;
            if (isAutoSkipped(field)) continue;
            Component component = createComponent(field);
            if (component == null) continue;

            HasValue<?, ?> hasValue = (HasValue<?, ?>) component;
            localBinder.forField((HasValue) hasValue).bind(field.getName());
            registerBoundField(field.getName(), hasValue);
            form.add(component);
        }

        if (configurator != null) configurator.accept(form);
        return form;
    }

    public void autoBindFields(Object fieldsHolder) {
        registerInstanceFields(fieldsHolder, Set.of());
    }

    public void autoBindFields(Object fieldsHolder, String... excludeFields) {
        if (excludeFields == null || excludeFields.length == 0) {
            autoBindFields(fieldsHolder);
            return;
        }
        registerInstanceFields(fieldsHolder, Set.of(excludeFields));
    }

    public void setEntity(String topicId, T bean) {
        setEntity(topicId, () -> bean);
    }

    public void setEntity(String topicId, SerializableSupplier<T> beanSupplier) {
        if (topicId == null) throw new IllegalArgumentException("topicId must not be null");
        if (beanSupplier == null) throw new IllegalArgumentException("beanSupplier must not be null");

        this.topicId = topicId;
        this.beanSupplier = beanSupplier;

        localBinder.readBean(beanSupplier.get());
        avatarGroup.setVisible(true);
        avatarGroup.setTopic(topicId);

        if (isEnabled()) {
            reconnectFieldSignals();
        }
        rebindInvitationSubscriptions();
    }

    public void clearEntity() {
        if (isEnabled()) {
            disable();
        }
        T empty = newEmptyBean();
        if (empty != null) {
            localBinder.readBean(empty);
        } else {
            localBinder.readBean(null);
        }
        this.topicId = null;
        this.beanSupplier = null;
        avatarGroup.setTopic(null);
        avatarGroup.setVisible(false);
        rebindInvitationSubscriptions();
    }

    /**
     * Activates collaboration on the current entity topic.
     *
     * <p>Current field values are used to seed any field signal that has not
     * yet been initialized by another collaborator. Otherwise the existing
     * shared value is adopted into the local field.
     */
    public void enable() {
        if (isEnabled() || topicId == null) return;
        enabledSignal.set(true);
        reconnectFieldSignals();
        broadcastCollabStarted(true);
    }

    /**
     * Deactivates collaboration — reverts to local-only mode while keeping the
     * current field values intact.
     */
    public void disable() {
        if (!isEnabled()) return;
        disconnectFieldSignals();
        enabledSignal.set(false);
        broadcastCollabStarted(false);
    }

    /** Toggles collaboration on/off. */
    public void toggle() {
        if (isEnabled()) disable();
        else enable();
    }

    /** Returns {@code true} when collaboration is currently active. */
    public boolean isEnabled() {
        return Boolean.TRUE.equals(enabledSignal.peek());
    }

    public ValueSignal<Boolean> enabledSignal() {
        return enabledSignal;
    }

    /**
     * Registers a handler that fires in <em>this</em> session when
     * <em>another</em> user enables collaboration on the same topic.
     */
    public void onCollaborationStarted(Component owner, Consumer<String> handler) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (handler == null) throw new IllegalArgumentException("handler must not be null");
        InvitationSubscription subscription = new InvitationSubscription(owner, handler);
        invitationSubscriptions.add(subscription);
        subscription.rebind(topicId);
    }

    /**
     * The underlying local {@link BeanValidationBinder}.
     * Use for {@code writeBeanIfValid()} / {@code addStatusChangeListener()} etc.
     */
    public BeanValidationBinder<T> binder() {
        return localBinder;
    }

    /**
     * The avatar group showing presence for the current topic.
     */
    public AvatarGroup avatarGroup() {
        return avatarGroup.avatarGroup();
    }

    /**
     * The pre-wired toggle button — state driven reactively by {@link #enabledSignal()}.
     */
    public Button toggleButton() {
        return toggleBtn;
    }

    /**
     * Returns the collaboration toggle {@link Button}.
     */
    public Button getToggleButton() {
        return toggleBtn;
    }

    private void registerInstanceFields(Object fieldsHolder, Set<String> excludedProperties) {
        for (Field field : resolveFields(fieldsHolder.getClass())) {
            if (excludedProperties.contains(field.getName())) continue;
            if (!beanPropertyTypes.containsKey(field.getName())) continue;
            field.setAccessible(true);
            try {
                Object value = field.get(fieldsHolder);
                if (value instanceof HasValue<?, ?> hasValue) {
                    try {
                        localBinder.forField((HasValue) hasValue).bind(field.getName());
                    } catch (IllegalArgumentException ignored) {
                        continue;
                    }
                    registerBoundField(field.getName(), hasValue);
                }
            } catch (IllegalAccessException ignored) {
                // skip
            }
        }
    }

    private void registerBoundField(String propertyName, HasValue<?, ?> field) {
        if (!beanPropertyTypes.containsKey(propertyName)) return;
        if (!(field instanceof Component component)) return;
        boundFields.putIfAbsent(propertyName,
                new BoundField(propertyName, beanPropertyTypes.get(propertyName), field, component));
    }

    private void reconnectFieldSignals() {
        disconnectFieldSignals();
        if (topicId == null) return;
        SharedMapSignal<String> initializedFields = SignalTopics.initializedFields(topicId);
        SharedMapSignal<String> editingUsers = SignalTopics.editingUsers(topicId);
        for (BoundField boundField : boundFields.values()) {
            boundField.connect(initializedFields, editingUsers);
        }
    }

    private void disconnectFieldSignals() {
        for (BoundField boundField : boundFields.values()) {
            boundField.disconnect();
        }
    }

    private void broadcastCollabStarted(boolean active) {
        if (topicId == null) return;
        SharedMapSignal<String> invitationMap = SignalTopics.invitations(topicId);
        invitationMap.put(localUser.getId(), active ? displayName(localUser) : null);
    }

    private void rebindInvitationSubscriptions() {
        for (InvitationSubscription subscription : invitationSubscriptions) {
            subscription.rebind(topicId);
        }
    }

    private T newEmptyBean() {
        try {
            return beanType.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            return null;
        }
    }

    private static String displayName(UserInfo user) {
        return user.getName() != null && !user.getName().isBlank() ? user.getName() : user.getId();
    }

    private static Iterable<Field> resolveFields(Class<?> clazz) {
        Map<String, Field> seen = new LinkedHashMap<>();
        for (Class<?> c = clazz; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                seen.putIfAbsent(field.getName(), field);
            }
        }
        return seen.values();
    }

    private static boolean isAutoSkipped(Field field) {
        int modifiers = field.getModifiers();
        if (Modifier.isStatic(modifiers) || Modifier.isTransient(modifiers)) return true;
        if (field.isAnnotationPresent(com.holonplatform.core.beans.Identifier.class)) return true;
        if (field.isAnnotationPresent(com.holonplatform.core.beans.Version.class)) return true;
        return switch (field.getName()) {
            case "id", "version", "serialVersionUID" -> true;
            default -> false;
        };
    }

    private static Component createComponent(Field field) {
        Class<?> type = field.getType();
        String label = toLabel(field.getName());

        if (type == String.class) {
            boolean hasEmail = Arrays.stream(field.getAnnotations())
                    .anyMatch(annotation -> annotation.annotationType().getSimpleName().equals("Email"));
            return hasEmail ? new EmailField(label) : new TextField(label);
        }
        if (type == Integer.class || type == int.class
                || type == Long.class || type == long.class) return new IntegerField(label);
        if (type == Double.class || type == double.class
                || type == Float.class || type == float.class
                || type == BigDecimal.class) return new NumberField(label);
        if (type == Boolean.class || type == boolean.class) return new Checkbox(label);
        if (type == LocalDate.class) return new DatePicker(label);
        if (type == LocalDateTime.class) return new DateTimePicker(label);
        if (type.isEnum()) {
            ComboBox box = new ComboBox<>(label);
            box.setItems(type.getEnumConstants());
            return box;
        }
        return null;
    }

    static String toLabel(String name) {
        if (name == null || name.isBlank()) return name;
        String spaced = CAMEL_SPLIT.matcher(name).replaceAll(" ");
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private Button buildToggleButton() {
        Button btn = Components.button()
                .text("Collaborate", "collab.collaborate")
                .icon(VaadinIcon.USERS)
                .tertiary()
                .styleName(CLASS_INACTIVE)
                .withClickListener(e -> toggle())
                .build();

        Signal.effect(btn, () -> {
            boolean on = enabledSignal.get();
            if (on) {
                btn.setText(LocalizationProvider.localize("Stop sharing", "collab.stop_sharing"));
                btn.setIcon(VaadinIcon.USER.create());
                btn.removeThemeVariants(ButtonVariant.LUMO_TERTIARY);
                btn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
                btn.removeClassName(CLASS_INACTIVE);
                btn.addClassName(CLASS_ACTIVE);
            } else {
                btn.setText(LocalizationProvider.localize("Collaborate", "collab.collaborate"));
                btn.setIcon(VaadinIcon.USERS.create());
                btn.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
                btn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
                btn.removeClassName(CLASS_ACTIVE);
                btn.addClassName(CLASS_INACTIVE);
            }
        });

        return btn;
    }

    private final class BoundField implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private final String propertyName;
        private final Class<?> propertyType;
        private final HasValue<?, ?> field;
        private final Component owner;

        private transient Registration localListener;
        private transient Registration remoteEffect;
        private transient Registration focusListener;
        private transient Registration blurListener;
        private transient Registration editingEffect;
        private transient SharedMapSignal<String> editingUsersRef;
        private transient boolean suppressPropagation;

        private BoundField(String propertyName, Class<?> propertyType, HasValue<?, ?> field, Component owner) {
            this.propertyName = propertyName;
            this.propertyType = propertyType;
            this.field = field;
            this.owner = owner;
        }

        private void connect(SharedMapSignal<String> initializedFields, SharedMapSignal<String> editingUsers) {
            SharedValueSignal<Object> sharedValue = SignalTopics.fieldValue(topicId, propertyName, propertyType);
            boolean initialized = initializedFields.peek().containsKey(propertyName);
            if (!initialized) {
                sharedValue.set(currentValue());
                initializedFields.put(propertyName, propertyName);
            } else {
                applySharedValue(sharedValue.peek());
            }

            localListener = ((HasValue) field).addValueChangeListener(event -> {
                if (!isEnabled() || suppressPropagation) return;
                sharedValue.set(event.getValue());
                initializedFields.put(propertyName, propertyName);
            });

            remoteEffect = Signal.effect(owner, () -> {
                Object shared = sharedValue.get();
                if (!Objects.equals(currentValue(), shared)) {
                    applySharedValue(shared);
                }
            });

            // ── "Who is editing this field" indicator ──────────────────────
            this.editingUsersRef = editingUsers;
            if (field instanceof com.vaadin.flow.component.Focusable<?> focusable) {
                focusListener = focusable.addFocusListener(event -> {
                    if (!isEnabled()) return;
                    editingUsers.put(propertyName, displayName(localUser));
                });
                blurListener = focusable.addBlurListener(event -> clearOwnEditingState());
            }
            editingEffect = Signal.effect(owner, () -> {
                SharedValueSignal<String> entry = editingUsers.get().get(propertyName);
                String editorName = entry != null ? entry.get() : null;
                boolean othersEditing = editorName != null && !displayName(localUser).equals(editorName);
                applyEditingIndicator(othersEditing ? editorName : null);
            });
        }

        private void disconnect() {
            if (localListener != null) {
                localListener.remove();
                localListener = null;
            }
            if (remoteEffect != null) {
                remoteEffect.remove();
                remoteEffect = null;
            }
            if (focusListener != null) {
                focusListener.remove();
                focusListener = null;
            }
            if (blurListener != null) {
                blurListener.remove();
                blurListener = null;
            }
            if (editingEffect != null) {
                editingEffect.remove();
                editingEffect = null;
            }
            clearOwnEditingState();
            applyEditingIndicator(null);
            editingUsersRef = null;
        }

        /** Removes this user's own "editing" marker, if still present, for this field. */
        private void clearOwnEditingState() {
            if (editingUsersRef == null) return;
            SharedValueSignal<String> entry = editingUsersRef.peek().get(propertyName);
            if (entry != null && displayName(localUser).equals(entry.peek())) {
                editingUsersRef.remove(propertyName);
            }
        }

        /**
         * Highlights the field with an outline + tooltip while another user has
         * it focused, or clears the highlight when {@code editorName} is
         * {@code null}.
         */
        private void applyEditingIndicator(String editorName) {
            boolean active = editorName != null;
            owner.getElement().getClassList().set("collab-field-editing", active);
            if (active) {
                owner.getElement().setProperty("title", editorName + " is editing this field");
                owner.getElement().getStyle().set("outline", "2px solid var(--lumo-primary-color, #1676f3)");
                owner.getElement().getStyle().set("outline-offset", "2px");
            } else {
                owner.getElement().removeProperty("title");
                owner.getElement().getStyle().remove("outline");
                owner.getElement().getStyle().remove("outline-offset");
            }
        }

        private Object currentValue() {
            return ((HasValue) field).getValue();
        }

        private void applySharedValue(Object value) {
            suppressPropagation = true;
            try {
                Object current = currentValue();
                if (Objects.equals(current, value)) return;
                if (value == null) {
                    ((HasValue) field).clear();
                } else {
                    ((HasValue) field).setValue(value);
                }
            } finally {
                suppressPropagation = false;
            }
        }
    }

    private final class InvitationSubscription implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private final Component owner;
        private final Consumer<String> handler;
        private transient Registration registration;
        private transient Map<String, String> previousSnapshot = new LinkedHashMap<>();
        private transient boolean initialized;

        private InvitationSubscription(Component owner, Consumer<String> handler) {
            this.owner = owner;
            this.handler = handler;
        }

        private void rebind(String activeTopicId) {
            if (registration != null) {
                registration.remove();
                registration = null;
            }
            previousSnapshot = new LinkedHashMap<>();
            initialized = false;

            if (activeTopicId == null || activeTopicId.isBlank()) return;

            SharedMapSignal<String> invitationMap = SignalTopics.invitations(activeTopicId);
            registration = Signal.effect(owner, () -> {
                Map<String, String> snapshot = new LinkedHashMap<>();
                invitationMap.get().forEach((userId, signal) -> snapshot.put(userId, signal.get()));

                if (initialized) {
                    snapshot.forEach((userId, inviterName) -> {
                        if (inviterName != null
                                && !localUser.getId().equals(userId)
                                && !Objects.equals(previousSnapshot.get(userId), inviterName)) {
                            handler.accept(inviterName);
                        }
                    });
                }

                previousSnapshot.clear();
                previousSnapshot.putAll(snapshot);
                initialized = true;
            });
        }
    }
}
