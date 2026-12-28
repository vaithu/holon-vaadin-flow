package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.bpmn.BpmnDesigner;
import com.iyensoft.vaadin.flow.bpmn.BpmnDiagrams;
import com.iyensoft.vaadin.flow.bpmn.BpmnElement;
import com.iyensoft.vaadin.flow.bpmn.BpmnMarker;
import com.iyensoft.vaadin.flow.bpmn.BpmnValidationIssue;
import com.iyensoft.vaadin.flow.bpmn.BpmnValidator;
import com.iyensoft.vaadin.flow.bpmn.BpmnViewer;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Pre;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.InMemoryUploadCallback;
import com.vaadin.flow.server.streams.UploadHandler;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/**
 * Demo page for the {@link BpmnDesigner} and {@link BpmnViewer} components.
 *
 * <p>Covers four scenarios:
 * <ol>
 *   <li>Designer – full palette, dirty tracking, export to BPMN XML</li>
 *   <li>Server-side property editor – selection drives a plain Vaadin form</li>
 *   <li>Read-only viewer – a specification diagram, no process engine involved</li>
 *   <li>Runtime monitoring – markers and badges showing live process state</li>
 * </ol>
 *
 * <p><strong>Note on layout:</strong> every toolbar on this page sits <em>above</em> the canvas or
 * in its top-left. The bpmn.io licence requires the watermark in the bottom-right corner of the
 * canvas to stay fully visible and unobstructed.
 */
@PageTitle("BPMN – Holon Demo")
@Route(value = "bpmn", layout = DemoMainLayout.class)
public class BpmnDemoView extends Div {

    private static final String CANVAS_HEIGHT = "480px";

    public BpmnDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var heading = new H1("BpmnDesigner & BpmnViewer");

        var description = new Paragraph(
                "Visual BPMN 2.0 modelling powered by bpmn-js. BpmnDesigner gives you an editable "
                + "canvas with a palette and undo/redo; BpmnViewer renders a diagram read-only with "
                + "pan and zoom. Element properties are edited with ordinary server-side Vaadin "
                + "components, so they can use entity pickers, validation and I18N."
        );

        add(heading, description,
            example1_designer(),
            example2_propertyEditor(),
            example3_specificationViewer(),
            example4_runtimeMonitoring(),
            example5_validation()
        );
    }

    // ── Example 1: the designer ───────────────────────────────────────────────

    private DemoExample example1_designer() {
        var designer = new BpmnDesigner(SampleDiagrams.ORDER_APPROVAL);
        designer.setHeight(CANVAS_HEIGHT);

        var status = new Div();
        status.setText("No unsaved changes");
        status.getStyle().set("color", "var(--app-secondary-text-color)");

        // Import is asynchronous, so the status line is settled from the ready event rather
        // than straight after setDiagram(). This also holds the label of whatever is being
        // imported, so the message can name the source; it stays null for the initial load.
        var pendingImport = new String[]{null};

        // Vaadin 25.3: Use whenAttached() for cleaner lifecycle setup
        designer.whenAttached(ui -> {
            designer.addDiagramChangedListener(e -> status.setText("Unsaved changes"));
            designer.addDiagramReadyListener(e -> {
                if (pendingImport[0] != null) {
                    status.setText("Imported " + pendingImport[0] + " — no unsaved changes");
                    pendingImport[0] = null;
                }
            });
            designer.addImportFailedListener(e -> {
                pendingImport[0] = null;
                showError("Could not load diagram: " + e.getMessage());
            });
            return () -> {};  // Return empty registration (no cleanup needed)
        });

        var undo = new Button(LucideIcon.ARROW_LEFT.create(), e -> designer.undo());
        undo.setTooltipText("Undo");
        var redo = new Button(LucideIcon.ARROW_RIGHT.create(), e -> designer.redo());
        redo.setTooltipText("Redo");
        var fit = new Button(LucideIcon.MAXIMIZE.create(), e -> designer.zoomToFit());
        fit.setTooltipText("Zoom to fit");

        var importMenu = buildImportMenu(designer, pendingImport);

        var export = new Button("Export BPMN XML", LucideIcon.DOWNLOAD.create(), e -> {
            UI ui = UI.getCurrent();
            designer.getDiagramXml().thenAccept(xml ->
                                                        ui.access(() -> {
                                                            showXml(xml);
                                                            status.setText("No unsaved changes");
                                                        }));
        });
        export.addThemeVariants(ButtonVariant.PRIMARY);

        // Toolbar ABOVE the canvas — never over the bottom-right watermark.
        var toolbar = LayoutBuilder.create(undo, redo, fit, importMenu, export, status)
                .horizontal().spacing().alignItems(AlignItems.CENTER).build();
        toolbar.setWidthFull();

        var layout = LayoutBuilder.create(toolbar, designer).vertical().build();
        layout.setWidthFull();

        return new DemoExample("1 – Designer (import, palette, undo/redo, export)", layout, """
                var designer = new BpmnDesigner(existingXml);   // or new BpmnDesigner() for a new process
                designer.setHeight("480px");

                designer.addDiagramChangedListener(e -> status.setText("Unsaved changes"));

                // Reading the diagram is asynchronous: it round-trips to the browser.
                // The future completes off the UI thread, so re-enter with ui.access(...).
                UI ui = UI.getCurrent();
                saveButton.addClickListener(e ->
                        designer.getDiagramXml().thenAccept(xml ->
                                ui.access(() -> service.save(xml))));

                // Importing is the mirror image: hand setDiagram(...) a BPMN 2.0 document,
                // from an upload, a paste, or a record you loaded.
                designer.setDiagram(Files.readString(path));

                // Validate FIRST. setDiagram() substitutes an empty diagram for anything that
                // is not BPMN, so importing the wrong file unchecked silently clears the canvas.
                if (!BpmnDiagrams.looksLikeBpmn(xml)) {
                    Notification.show("Not a BPMN 2.0 document");
                    return;
                }
                designer.setDiagram(xml);

                // Import is async: confirm from the ready event, not after setDiagram() returns.
                designer.addDiagramReadyListener(e -> status.setText("Imported"));
                designer.addImportFailedListener(e -> Notification.show(e.getMessage()));

                add(toolbar, designer);   // toolbar ABOVE the canvas: keep the
                                          // bottom-right bpmn.io watermark clear
                """);
    }




    // ── Import options ────────────────────────────────────────────────────────


    private MenuBar buildImportMenu(BpmnDesigner designer, String[] pendingImport) {
        var menu = new MenuBar();
        var root = menu.addItem(LayoutBuilder.create(LucideIcon.UPLOAD.create(), new Span("Import BPMN"))
                .horizontal().spacing().build());
        var items = root.getSubMenu();

        items.addItem("From file…", e -> openFileImportDialog(designer, pendingImport));
        items.addItem("Paste BPMN XML…", e -> openPasteImportDialog(designer, pendingImport));

        var samples = items.addItem("Load a sample").getSubMenu();
        samples.addItem("Order approval", e ->
                applyImport(designer, pendingImport, SampleDiagrams.ORDER_APPROVAL, "sample “Order approval”"));
        samples.addItem("Customer onboarding", e ->
                applyImport(designer, pendingImport, SampleDiagrams.CUSTOMER_ONBOARDING, "sample “Customer onboarding”"));

        items.addItem("New empty process", e ->
                applyImport(designer, pendingImport, BpmnDiagrams.emptyDiagram(), "a new empty process"));

        return menu;
    }


    private void openFileImportDialog(BpmnDesigner designer, String[] pendingImport) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Import BPMN from file");
        dialog.setWidth("560px");
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()));

        var upload = new Upload(createUploadHandler(designer, pendingImport, dialog));
        upload.setAcceptedFileTypes(".bpmn", ".xml", "application/xml", "text/xml");
        upload.setMaxFiles(1);
        upload.setMaxFileSize(2 * 1024 * 1024);
        upload.setDropLabel(new Span("Drop a .bpmn or .xml file here"));
        upload.setWidthFull();
        upload.addFileRejectedListener(e -> showError(e.getErrorMessage()));

        dialog.add(upload);
        dialog.open();
    }

    private UploadHandler createUploadHandler(BpmnDesigner designer, String[] pendingImport, Dialog dialog) {
        InMemoryUploadCallback callback = (metadata, data) -> {
            String xml = new String(data, StandardCharsets.UTF_8);
            if (applyImport(designer, pendingImport, xml, metadata.fileName())) {
                dialog.close();
            } else {
                // Rejected as non-BPMN — keep the dialog open so another file can be picked.
                showError("\"" + metadata.fileName() + "\" doesn't look like a valid BPMN file.");
            }
        };

        return UploadHandler.inMemory(callback)
                .whenComplete(success -> {
                    if (!success) {
                        showError("Upload failed.");
                    }
                });
    }


    private void openPasteImportDialog(BpmnDesigner designer, String[] pendingImport) {
        var xmlArea = new TextArea();
        xmlArea.setWidthFull();
        xmlArea.setHeight("360px");
        xmlArea.setPlaceholder("Paste a BPMN 2.0 document here…");
        xmlArea.getStyle().set("font-family", "monospace");

        var dialog = new Dialog(xmlArea);
        dialog.setHeaderTitle("Import BPMN XML");
        dialog.setWidth("900px");
        dialog.setAutofocus(true);  // Vaadin 25.3: auto-focus the dialog when opened

        var confirm = new Button("Import", e -> {
            if (applyImport(designer, pendingImport, xmlArea.getValue(), "pasted XML")) {
                dialog.close();
            }
        });
        confirm.addThemeVariants(ButtonVariant.PRIMARY);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), confirm);

        // Vaadin 25.3: whenAttached() for cleaner setup
        xmlArea.whenAttached(ui -> {
            xmlArea.focus();  // Auto-focus the text area when dialog opens
            return () -> {};  // Return empty registration (no cleanup needed)
        });

        dialog.open();
    }


    private boolean applyImport(BpmnDesigner designer, String[] pendingImport,
                                String xml, String source) {
        if (xml == null || xml.isBlank()) {
            showError("Nothing to import — no BPMN XML was provided.");
            return false;
        }
        if (!BpmnDiagrams.looksLikeBpmn(xml)) {
            showError(source + " is not a BPMN 2.0 document — the current diagram was kept.");
            return false;
        }
        // Settled by the ready/failed listeners, which is where the outcome is actually known.
        pendingImport[0] = source;
        designer.setDiagram(xml);
        return true;
    }

    private static void showError(String message) {
        var notification = Notification.show(message, 5_000, Notification.Position.MIDDLE);
        notification.addThemeVariants(NotificationVariant.ERROR);
    }

    // ── Example 2: server-side property editor ────────────────────────────────

    private DemoExample example2_propertyEditor() {
        var designer = new BpmnDesigner(SampleDiagrams.ORDER_APPROVAL);
        designer.setHeight(CANVAS_HEIGHT);
        designer.setRestrictedPalette();

        var elementType = new Div();
        elementType.getStyle()
                .set("font-weight", "600")
                .set("color", "var(--app-secondary-text-color)");
        elementType.setText("Select an element");

        var nameField = new TextField("Name");
        nameField.setWidthFull();
        nameField.setEnabled(false);

        var documentation = new TextArea("Documentation");
        documentation.setWidthFull();
        documentation.setHeight("120px");
        documentation.setEnabled(false);

        var assignee = new TextField("Assignee (flowable:assignee)");
        assignee.setWidthFull();
        assignee.setEnabled(false);

        // Holds the id of the element currently being edited.
        var selectedId = new String[]{null};

        designer.addElementSelectedListener(e -> e.getElement().ifPresentOrElse(
                element -> {
                    selectedId[0] = element.id();
                    elementType.setText(element.simpleType() + "  ·  " + element.id());
                    nameField.setValue(element.name());
                    documentation.setValue(element.documentation());
                    nameField.setEnabled(true);
                    documentation.setEnabled(true);
                    // Only user tasks have an assignee — the form adapts to the element type.
                    assignee.setEnabled(element.isUserTask());
                    assignee.setValue("");
                },
                () -> {
                    selectedId[0] = null;
                    elementType.setText("Select an element");
                    nameField.clear();
                    documentation.clear();
                    assignee.clear();
                    nameField.setEnabled(false);
                    documentation.setEnabled(false);
                    assignee.setEnabled(false);
                }));

        nameField.addValueChangeListener(e -> {
            if (e.isFromClient() && selectedId[0] != null) {
                designer.updateProperty(selectedId[0], "name", e.getValue());
            }
        });
        assignee.addValueChangeListener(e -> {
            if (e.isFromClient() && selectedId[0] != null) {
                designer.updateProperty(selectedId[0], "flowable:assignee", e.getValue());
            }
        });

        var panel = LayoutBuilder.create(elementType, nameField, assignee, documentation).vertical().spacing()
                .padding().width("320px").build();
        panel.getStyle()
                .set("background", "var(--app-contrast-5pct)")
                .set("border-radius", "var(--app-border-radius-m)");

        // Flex row: the canvas SHRINKS to make room for the panel rather than being
        // overlaid by it, which would cover the watermark.
        var row = LayoutBuilder.create(designer, panel).horizontal().spacing().flexGrow(designer).build();
        row.setWidthFull();
        panel.addClassName(CssClasses.CLASS_FLEX_SHRINK_0);

        return new DemoExample("2 – Server-side property editor", row, """
                // No bpmn-js properties panel: the selection drives ordinary Vaadin fields,
                // so properties can use entity pickers, validation, roles and I18N.

                designer.addElementSelectedListener(e -> e.getElement().ifPresentOrElse(
                        element -> {
                            selectedId = element.id();
                            nameField.setValue(element.name());
                            assignee.setEnabled(element.isUserTask());   // form adapts to type
                        },
                        () -> form.clear()));                            // selection cleared

                nameField.addValueChangeListener(e -> {
                    if (e.isFromClient()) {
                        designer.updateProperty(selectedId, "name", e.getValue());
                    }
                });

                // Optional: trim the palette to the subset you support.
                designer.setRestrictedPalette();

                // Flex row so the canvas SHRINKS beside the panel instead of being overlaid.
                var row = LayoutBuilder.create(designer, panel).horizontal().spacing().flexGrow(designer).build();
                panel.addClassName(CssClasses.CLASS_FLEX_SHRINK_0);
                """);
    }

    // ── Example 3: read-only specification viewer ─────────────────────────────

    private DemoExample example3_specificationViewer() {
        var viewer = new BpmnViewer(SampleDiagrams.CUSTOMER_ONBOARDING);
        viewer.setHeight(CANVAS_HEIGHT);

        var info = new Div();
        info.setText("Click a task — those named \"UC-nnn …\" report their use case id.");
        info.getStyle().set("color", "var(--app-secondary-text-color)");

        viewer.addElementClickListener(e -> {
            BpmnElement element = e.getElement();
            String label = element.useCaseId()
                    .map(uc -> "Use case " + uc + " → " + element.name())
                    .orElse(element.simpleType() + ": " + element.displayLabel());
            info.setText(label);
        });

        var layout = LayoutBuilder.create(info, viewer).vertical().build();
        layout.setWidthFull();

        return new DemoExample("3 – Read-only viewer (specification diagram)", layout, """
                // Specification diagrams are plain BPMN with isExecutable="false" and no engine
                // namespace. Rendering them needs no process engine at all.
                var viewer = new BpmnViewer(Files.readString(processPath));

                // Tasks named "UC-004 Find Owners by Last Name" carry their use case id,
                // so the diagram can link straight to the specification.
                viewer.addElementClickListener(e -> e.getElement().useCaseId()
                        .ifPresent(id -> ui.navigate(UseCaseView.class, id)));
                """);
    }

    // ── Example 4: runtime monitoring ─────────────────────────────────────────

    private DemoExample example4_runtimeMonitoring() {
        var viewer = new BpmnViewer(SampleDiagrams.ORDER_APPROVAL);
        viewer.setHeight(CANVAS_HEIGHT);

        // Vaadin 25.3: Use whenAttached() for cleaner lifecycle setup
        viewer.whenAttached(ui -> {
            // Decorate only once the import has finished — before that there is nothing to decorate.
            viewer.addDiagramReadyListener(e -> applyRuntimeState(viewer));
            return () -> {};  // Return empty registration (no cleanup needed)
        });

        var replay = new Button("Replay state", LucideIcon.REFRESH_CW.create(), e -> {
            viewer.clearMarkers();
            viewer.clearOverlays();
            applyRuntimeState(viewer);
        });

        var clear = new Button("Clear", LucideIcon.ERASER.create(), e -> {
            viewer.clearMarkers();
            viewer.clearOverlays();
        });

        var toolbar = LayoutBuilder.create(replay, clear).horizontal().spacing().build();
        toolbar.setWidthFull();

        var layout = LayoutBuilder.create(toolbar, viewer).vertical().build();
        layout.setWidthFull();

        return new DemoExample("4 – Runtime monitoring (markers & badges)", layout, """
                var viewer = new BpmnViewer(repository.getProcessXml(definitionId));

                // Decorate only after the diagram is ready.
                viewer.addDiagramReadyListener(e -> {
                    viewer.addMarkers(runtime.completedActivityIds(instanceId), BpmnMarker.COMPLETED);
                    viewer.addMarkers(runtime.activeActivityIds(instanceId),    BpmnMarker.ACTIVE);
                    viewer.addMarker("Activity_Ship", BpmnMarker.FAILED);

                    viewer.addOverlay("Activity_Approve", "3 waiting");
                });

                // Unknown element ids are ignored, so runtime data drifting from the
                // deployed diagram degrades quietly instead of throwing.
                """);
    }

    private void applyRuntimeState(BpmnViewer viewer) {
        viewer.addMarkers(List.of("StartEvent_1", "Activity_Receive"), BpmnMarker.COMPLETED);
        viewer.addMarker("Activity_Approve", BpmnMarker.ACTIVE);
        viewer.addMarker("Activity_Ship", BpmnMarker.SKIPPED);
        viewer.addBadge("Activity_Approve", "3 waiting");
        viewer.addBadge("Activity_Receive", "12");
    }

    // ── Example 5: validation before deploy ───────────────────────────────────

    private DemoExample example5_validation() {
        var designer = new BpmnDesigner(SampleDiagrams.ORDER_APPROVAL);
        designer.setHeight(CANVAS_HEIGHT);

        var report = LayoutBuilder.create().vertical().styleName(CssClasses.CLASS_UI_WIDTH_FULL).build();

        var validate = new Button("Validate", LucideIcon.CHECK_CIRCLE.create(), e -> {
            UI ui = UI.getCurrent();
            designer.getDiagramXml().thenAccept(xml ->
                                                        ui.access(() -> renderValidationReport(report, xml)));
        });
        validate.addThemeVariants(ButtonVariant.PRIMARY);

        var hint = new Div();
        hint.setText("Delete a gateway condition or a task assignee, then validate again.");
        hint.getStyle().set("color", "var(--app-secondary-text-color)");

        var toolbar = LayoutBuilder.create(validate, hint).horizontal().spacing()
                .alignItems(AlignItems.CENTER).build();
        toolbar.setWidthFull();

        var layout = LayoutBuilder.create(toolbar, designer, report).vertical().build();
        layout.setWidthFull();

        return new DemoExample("5 – Validate before deploy", layout, """
                // Structural linting with no process engine required.
                var validator = new BpmnValidator()
                        .withSupportedTypes(Set.of("startEvent", "endEvent", "userTask",
                                                   "serviceTask", "exclusiveGateway",
                                                   "sequenceFlow"));

                designer.getDiagramXml().thenAccept(xml -> ui.access(() -> {
                    List<BpmnValidationIssue> issues = validator.validate(xml);

                    if (issues.stream().anyMatch(BpmnValidationIssue::isError)) {
                        Notification.show("Cannot deploy: " + issues.getFirst().message());
                        return;
                    }
                    service.deploy(xml);
                }));

                // Executable-process rules are skipped when isExecutable="false", so
                // specification diagrams are never reported as broken.
                """);
    }

    private void renderValidationReport(Layout report, String xml) {
        report.removeAll();

        List<BpmnValidationIssue> issues = new BpmnValidator()
                .withSupportedTypes(Set.of("startEvent", "endEvent", "userTask", "serviceTask",
                                           "exclusiveGateway", "sequenceFlow"))
                .validate(xml);

        if (issues.isEmpty()) {
            var ok = new Div();
            ok.setText("✔  No issues — the process is deployable.");
            ok.getStyle()
                    .set("color", "var(--app-success-text-color)")
                    .set("padding", "var(--app-space-s)");
            report.add(ok);
            return;
        }

        for (BpmnValidationIssue issue : issues) {
            var row = new Div();
            row.setText(switch (issue.severity()) {
                case ERROR -> "✖  ";
                case WARNING -> "▲  ";
                case INFO -> "ℹ  ";
            } + issue.message() + "   [" + issue.rule() + "]");
            row.getStyle()
                    .set("color", issue.isError()
                                  ? "var(--app-error-text-color)"
                                  : "var(--app-secondary-text-color)")
                    .set("padding", "2px var(--app-space-s)")
                    .set("font-size", "var(--app-font-size-s)");
            report.add(row);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void showXml(String xml) {
        var pre = new Pre(xml);
        pre.getStyle()
                .set("font-size", "12px")
                .set("max-height", "60vh")
                .set("overflow", "auto")
                .set("white-space", "pre-wrap");

        var dialog = new Dialog(pre);
        dialog.setHeaderTitle("Exported BPMN 2.0 — process "
                              + BpmnDiagrams.readProcessId(xml));
        dialog.setWidth("900px");
        dialog.setAutofocus(true);  // Vaadin 25.3: auto-focus the dialog when opened
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
    }
}






