package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.Input;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.server.streams.UploadHandler;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;

import java.io.Serial;
import java.util.Base64;

/**
 * A composite "avatar picker" row: a circular {@link Avatar} (auto-generating initials from a
 * name), an info block (name + subtitle caption) and two actions — one to reset the avatar back
 * to its auto-generated initials, and one to upload a custom logo/photo image.
 *
 * <p>The uploaded image is read in memory and applied to the {@link Avatar} as a base64 data URL,
 * so no server-side file storage or stream resource wiring is required by the caller.</p>
 *
 * <h3>Structure</h3>
 * <pre>
 * ┌───────────────────────────────────────────────────────────┐
 * │  (AB)   Atelier Tremblay                                   │
 * │         Auto-generated from initials · shown across CRM   │
 * │         [ Initials ]  [ Upload logo ]                      │
 * └───────────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * AvatarPicker picker = Components.avatarPicker("Atelier Tremblay");
 * picker.setColorIndex(1);
 *
 * // Keep the avatar name in sync with an Input field:
 * picker.bindNameSource(accountNameInput);
 * }</pre>
 *
 * <h3>CSS file</h3>
 * {@code META-INF/resources/avatar-picker.css} — BEM root: {@code .avp}
 */
@StyleSheet("context://avatar-picker.css")
public class AvatarPicker extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final int DEFAULT_MAX_FILE_SIZE = 5 * 1024 * 1024;

    // ── BEM class constants ───────────────────────────────────────────────

    private static final String CSS_ROOT    = CssClasses.CLASS_AVP;
    private static final String CSS_AVATAR  = CssClasses.CLASS_AVP_AVATAR;
    private static final String CSS_INFO    = CssClasses.CLASS_AVP_INFO;
    private static final String CSS_NAME    = CssClasses.CLASS_AVP_NAME;
    private static final String CSS_SUB     = CssClasses.CLASS_AVP_SUB;
    private static final String CSS_ACTIONS = CssClasses.CLASS_AVP_ACTIONS;

    // ── DOM structure ─────────────────────────────────────────────────────

    private final Avatar avatar;
    private final Span   nameSpan     = new Span();
    private Span subtitleSpan;
    private Button initialsButton;
    private final Button uploadButton = new Button(UIUtils.translate("Upload logo", "avatar_picker.upload_button"));
    private final Upload upload;
    private final Div info = new Div();
    private final Div actions = new Div();
    private Span feedback;

    private Runnable onImageUploaded;

    // ── Constructors ──────────────────────────────────────────────────────

    /**
     * Creates an {@code AvatarPicker} with the default subtitle caption.
     *
     * @param name display name of the entity/person (initials derived automatically)
     */
    public AvatarPicker(String name) {
        this(name, UIUtils.translate(
                "Auto-generated from initials · shown across the CRM", "avatar_picker.default_subtitle"));
    }

    /**
     * Creates an {@code AvatarPicker} with a custom subtitle caption.
     *
     * @param name     display name of the entity/person (initials derived automatically)
     * @param subtitle caption shown below the name (may be {@code null} to hide it)
     */
    public AvatarPicker(String name, String subtitle) {
        addClassName(CSS_ROOT);
        getElement().setAttribute("role", "group");
        getElement().setAttribute("aria-label", UIUtils.translate("Image upload", "avatar_picker.label"));

        avatar = new Avatar(name);
        avatar.addClassName(CSS_AVATAR);

        nameSpan.addClassName(CSS_NAME);
        nameSpan.setText(name != null ? name : "");

        info.add(nameSpan);
        info.addClassName(CSS_INFO);
        setSubtitle(subtitle);

        initialsButton = new Button(UIUtils.translate("Initials", "avatar_picker.initials_button"));
        initialsButton.addClickListener(e -> resetToInitials());

        upload = new Upload(UploadHandler.inMemory(this::handleUpload)
                .whenComplete(success -> {
                    if (!success) {
                        showFeedback(UIUtils.translate("Image upload failed. Please try again.",
                                "avatar_picker.upload_failed"), true);
                    }
                }));
        upload.setAcceptedMimeTypes("image/*");
        upload.setMaxFileSize(DEFAULT_MAX_FILE_SIZE);
        upload.setMaxFiles(1);
        upload.setDropAllowed(false);
        upload.setUploadButton(uploadButton);
        upload.addFileRejectedListener(e -> showFeedback(e.getErrorMessage(), true));

        actions.add(initialsButton, upload);
        actions.addClassName(CSS_ACTIONS);

        add(avatar, info, actions);
    }

    // ── Name / subtitle ───────────────────────────────────────────────────

    /**
     * Updates the displayed name. Re-derives the avatar's initials unless a custom image has been
     * uploaded (uploading an image does not get cleared by a name change).
     *
     * @param name new name; {@code null} clears the field
     * @return this (fluent)
     */
    public AvatarPicker setName(String name) {
        nameSpan.setText(name != null ? name : "");
        avatar.setName(name);
        return this;
    }

    /**
     * Updates the subtitle caption shown below the name.
     *
     * @param subtitle new subtitle text; {@code null} or empty hides the line
     * @return this (fluent)
     */
    public AvatarPicker setSubtitle(String subtitle) {
        if (subtitle == null || subtitle.isEmpty()) {
            if (subtitleSpan != null) {
                info.remove(subtitleSpan);
                subtitleSpan = null;
            }
        } else {
            if (subtitleSpan == null) {
                subtitleSpan = new Span();
                subtitleSpan.addClassName(CSS_SUB);
                info.add(subtitleSpan);
            }
            subtitleSpan.setText(subtitle);
        }
        return this;
    }

    /**
     * Binds this picker's name (and avatar initials) to an {@link Input} field, keeping them in
     * sync on every value change. The current value is applied immediately.
     *
     * @param nameSource the {@link Input} providing the name value (not null)
     * @return this (fluent)
     */
    public AvatarPicker bindNameSource(Input<String> nameSource) {
        nameSource.addValueChangeListener(e -> setName(nameSource.getValue()));
        setName(nameSource.getValue());
        return this;
    }

    // ── Avatar colour / access ────────────────────────────────────────────

    /**
     * Sets the avatar background colour index (delegates to {@link Avatar#setColorIndex(Integer)}).
     *
     * @param index colour index
     * @return this (fluent)
     */
    public AvatarPicker setColorIndex(int index) {
        avatar.setColorIndex(index);
        return this;
    }

    /**
     * Gets the underlying {@link Avatar} component, for advanced configuration (size, tooltip, etc.).
     *
     * @return the avatar component
     */
    public Avatar getAvatar() {
        return avatar;
    }

    // ── Action buttons customization ──────────────────────────────────────

    /**
     * Overrides the "Initials" button label (default: {@code "Initials"}).
     *
     * @param text new label
     * @return this (fluent)
     */
    public AvatarPicker setInitialsButtonText(String text) {
        if (initialsButton != null) {
            initialsButton.setText(text);
        }
        return this;
    }

    /**
     * Overrides the "Upload logo" button label (default: {@code "Upload logo"}).
     *
     * @param text new label
     * @return this (fluent)
     */
    public AvatarPicker setUploadButtonText(String text) {
        uploadButton.setText(text);
        return this;
    }

    /**
     * Removes the "Initials" reset button entirely.
     *
     * @return this (fluent)
     */
    public AvatarPicker hideInitialsButton() {
        if (initialsButton != null) {
            actions.remove(initialsButton);
            initialsButton = null;
        }
        return this;
    }

    /**
     * Restricts the accepted upload MIME types (default: {@code "image/*"}).
     *
     * @param acceptedMimeTypes accepted MIME types
     * @return this (fluent)
     */
    public AvatarPicker setAcceptedFileTypes(String... acceptedMimeTypes) {
        upload.setAcceptedMimeTypes(acceptedMimeTypes);
        return this;
    }

    /**
     * Restricts the maximum accepted upload file size, in bytes (default: 5 MiB).
     *
     * @param maxFileSize maximum file size in bytes
     * @return this (fluent)
     */
    public AvatarPicker setMaxFileSize(int maxFileSize) {
        upload.setMaxFileSize(maxFileSize);
        return this;
    }

    /**
     * Registers a callback invoked right after a logo image has been successfully uploaded and
     * applied to the avatar.
     *
     * @param onImageUploaded callback to run after a successful upload
     * @return this (fluent)
     */
    public AvatarPicker onImageUploaded(Runnable onImageUploaded) {
        this.onImageUploaded = onImageUploaded;
        return this;
    }

    // ── Internal ───────────────────────────────────────────────────────────

    /**
     * Clears any custom uploaded image, reverting the avatar to its auto-generated initials.
     */
    public void resetToInitials() {
        avatar.setImage(null);
        upload.clearFileList();
        clearFeedback();
    }

    private void handleUpload(com.vaadin.flow.server.streams.UploadMetadata metadata, byte[] data) {
        if (data.length == 0 || (upload.getMaxFileSize() > 0 && data.length > upload.getMaxFileSize())) {
            showFeedback(UIUtils.translate("Image is empty or exceeds the upload size limit.",
                    "avatar_picker.invalid_size"), true);
            upload.clearFileList();
            return;
        }
        String contentType = metadata.contentType() != null ? metadata.contentType() : "image/png";
        String base64 = Base64.getEncoder().encodeToString(data);
        avatar.setImage("data:" + contentType + ";base64," + base64);
        upload.clearFileList();
        if (onImageUploaded != null) {
            onImageUploaded.run();
        }
        showFeedback(UIUtils.translate("Image uploaded", "avatar_picker.uploaded"), false);
    }

    private void showFeedback(String text, boolean error) {
        if (feedback == null) {
            feedback = new Span();
            feedback.addClassName(CssClasses.CLASS_AVP_FEEDBACK);
            add(feedback);
        }
        feedback.getElement().setAttribute("role", error ? "alert" : "status");
        feedback.getElement().setAttribute("aria-atomic", "true");
        feedback.setClassName(CssClasses.CLASS_AVP_FEEDBACK_ERROR, error);
        feedback.setText(text);
    }

    private void clearFeedback() {
        if (feedback != null) {
            remove(feedback);
            feedback = null;
        }
    }
}

