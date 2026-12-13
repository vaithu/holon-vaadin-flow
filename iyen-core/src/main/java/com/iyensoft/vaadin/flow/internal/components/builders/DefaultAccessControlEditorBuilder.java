package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.AccessControlEditor;
import com.iyensoft.vaadin.flow.components.builders.AccessControlEditorBuilder;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.shared.HasTooltip;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.List;

public class DefaultAccessControlEditorBuilder
        extends AbstractComponentConfigurator<AccessControlEditor, AccessControlEditorBuilder>
        implements AccessControlEditorBuilder {

    private AccessControlEditor.Definition definition;
    private Consumer<AccessControlEditor.Definition> saveListener;
    private Runnable cancelListener;
    private String version = "";
    private Function<AccessControlEditor.SaveRequest, AccessControlEditor.SaveResult> saveHandler;

    public DefaultAccessControlEditorBuilder() {
        super(new AccessControlEditor());
    }

    @Override
    public AccessControlEditorBuilder definition(AccessControlEditor.Definition definition) {
        return definition(definition, "");
    }

    @Override
    public AccessControlEditorBuilder definition(AccessControlEditor.Definition definition, String version) {
        this.definition = Objects.requireNonNull(definition, "definition");
        this.version = Objects.requireNonNull(version, "version");
        return this;
    }

    @Override
    public AccessControlEditorBuilder actions(List<AccessControlEditor.Action> actions) {
        getComponent().setActions(actions);
        return this;
    }

    @Override
    public AccessControlEditorBuilder editingPolicy(AccessControlEditor.EditingPolicy policy) {
        getComponent().setEditingPolicy(policy);
        return this;
    }

    @Override
    public AccessControlEditorBuilder roleHierarchy(boolean visible) {
        getComponent().setRoleHierarchyVisible(visible);
        return this;
    }

    @Override
    public AccessControlEditorBuilder saveHandler(
            Function<AccessControlEditor.SaveRequest, AccessControlEditor.SaveResult> handler) {
        saveHandler = Objects.requireNonNull(handler, "handler");
        return this;
    }

    @Override
    public AccessControlEditorBuilder onSave(Consumer<AccessControlEditor.Definition> listener) {
        saveListener = Objects.requireNonNull(listener, "listener");
        return this;
    }

    @Override
    public AccessControlEditorBuilder onCancel(Runnable listener) {
        cancelListener = Objects.requireNonNull(listener, "listener");
        return this;
    }

    @Override
    public AccessControlEditor build() {
        if (definition == null) {
            throw new IllegalStateException("An access control definition is required");
        }
        AccessControlEditor component = getComponent();
        if (saveListener != null && saveHandler != null) {
            throw new IllegalStateException("Use either onSave or saveHandler, not both");
        }
        component.setDefinition(definition, version);
        if (saveListener != null) {
            component.setSaveHandler(request -> {
                saveListener.accept(request.definition());
                return AccessControlEditor.SaveResult.saved(request.expectedVersion());
            });
        } else if (saveHandler != null) {
            component.setSaveHandler(saveHandler);
        }
        if (cancelListener != null) {
            component.addCancelListener(event -> cancelListener.run());
        }
        applyPostProcessors();
        return component;
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }

    @Override
    protected AccessControlEditorBuilder getConfigurator() {
        return this;
    }
}
