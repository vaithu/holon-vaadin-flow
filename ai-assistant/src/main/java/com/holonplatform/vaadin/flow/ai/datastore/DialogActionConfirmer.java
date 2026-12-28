package com.holonplatform.vaadin.flow.ai.datastore;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.iyensoft.vaadin.flow.components.Components;
import com.vaadin.flow.component.UI;


/**
 * An {@link ActionConfirmer} that shows a modal Holon question dialog in the user's UI and waits
 * for the answer. Anything but an explicit "Confirm" — cancel, Esc, no answer within the timeout,
 * a detached UI — means "no".
 *
 * <p>Create it for the UI of the view that hosts the assistant, on the UI thread. It must be used
 * with a streaming provider or one running in the background, so the tool runs off the UI thread;
 * called on the UI thread it refuses instead of deadlocking.
 */
public class DialogActionConfirmer implements ActionConfirmer {

    private static final System.Logger LOG = System.getLogger(DialogActionConfirmer.class.getName());

    private final UI ui;
    private final long timeoutSeconds;

    /**
     * @param ui the UI to show the dialog in (not null)
     */
    public DialogActionConfirmer(UI ui) {
        this(ui, 120);
    }

    /**
     * @param ui             the UI to show the dialog in (not null)
     * @param timeoutSeconds seconds to wait for an answer before refusing
     */
    public DialogActionConfirmer(UI ui, long timeoutSeconds) {
        this.ui = Objects.requireNonNull(ui, "ui must not be null");
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public boolean confirm(String description) {
        if (UI.getCurrent() != null) {
            LOG.log(System.Logger.Level.WARNING,
                    "Cannot ask for confirmation on the UI thread; enable streaming or background execution");
            return false;
        }
        CompletableFuture<Boolean> answer = new CompletableFuture<>();
        try {
            ui.access(() -> {
                Components.dialog.question(answer::complete)
                        .text(description)
                        .withOpenedChangeListener(e -> {
                            if (!e.isOpened()) {
                                answer.complete(false);
                            }
                        })
                        .open();
            });
            return answer.get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            LOG.log(System.Logger.Level.WARNING, "No confirmation obtained: " + e);
            return false;
        }
    }

}
