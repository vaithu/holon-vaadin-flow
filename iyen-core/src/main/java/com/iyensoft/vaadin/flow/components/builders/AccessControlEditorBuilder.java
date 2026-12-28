package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.AccessControlEditor;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.List;

public interface AccessControlEditorBuilder
        extends ComponentBuilder<AccessControlEditor, AccessControlEditorBuilder> {

    AccessControlEditorBuilder definition(AccessControlEditor.Definition definition);

    AccessControlEditorBuilder definition(AccessControlEditor.Definition definition, String version);

    AccessControlEditorBuilder actions(List<AccessControlEditor.Action> actions);

    AccessControlEditorBuilder editingPolicy(AccessControlEditor.EditingPolicy policy);

    /** Controls role metadata presentation only, without removing it from saves. Visible by default. */
    AccessControlEditorBuilder roleHierarchy(boolean visible);

    /**
     * Configures synchronous persistence with explicit success/rejection and an application-owned version token.
     * Mutually exclusive with onSave.
     */
    AccessControlEditorBuilder saveHandler(
            Function<AccessControlEditor.SaveRequest, AccessControlEditor.SaveResult> handler);

    /**
     * Convenience persistence callback. A normal return accepts the save; exceptions propagate and preserve the draft.
     * Use saveHandler for rejection messages and optimistic concurrency.
     */
    AccessControlEditorBuilder onSave(Consumer<AccessControlEditor.Definition> listener);

    AccessControlEditorBuilder onCancel(Runnable listener);

    static AccessControlEditorBuilder create() {
        return new com.iyensoft.vaadin.flow.internal.components.builders.DefaultAccessControlEditorBuilder();
    }
}
