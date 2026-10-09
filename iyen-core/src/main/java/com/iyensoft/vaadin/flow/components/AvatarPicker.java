package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.Input;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.server.streams.UploadHandler;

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

    private static final String DEFAULT_SUBTITLE = "Auto-generated from initials · shown across the CRM";

    // ── BEM class constants ───────────────────────────────────────────────

    private static final String CSS_ROOT    = "avp";
    private static final String CSS_AVATAR  = "avp__avatar";
    private static final String CSS_INFO    = "avp__info";
    private static final String CSS_NAME    = "avp__name";
    private static final String CSS_SUB     = "avp__sub";
    private static final String CSS_ACTIONS = "avp__actions";

    // ── DOM structure ─────────────────────────────────────────────────────

    private final Avatar avatar;
    private final Span   nameSpan     = new Span();
    private final Span   subtitleSpan = new Span();
    private final Button initialsButton = new Button("Initials");
    private final Button uploadButton   = new Button("Upload logo");
    private final Upload upload;

    private Runnable onImageUploaded;

    // ── Constructors ──────────────────────────────────────────────────────

    /**
     * Creates an {@code AvatarPicker} with the default subtitle caption.
     *
     * @param name display name of the entity/person (initials derived automatically)
     */
    public AvatarPicker(String name) {
        this(name, DEFAULT_SUBTITLE);
    }

    /**
     * Creates an {@code AvatarPicker} with a custom subtitle caption.
     *
     * @param name     display name of the entity/person (initials derived automatically)
     * @param subtitle caption shown below the name (may be {@code null} to hide it)
     */
    public AvatarPicker(String name, String subtitle) {
        addClassName(CSS_ROOT);

        avatar = new Avatar(name);
        avatar.addClassName(CSS_AVATAR);

        nameSpan.addClassName(CSS_NAME);
        nameSpan.setText(name != null ? name : "");

        subtitleSpan.addClassName(CSS_SUB);
        setSubtitle(subtitle);

        Div info = new Div(nameSpan, subtitleSpan);
        info.addClassName(CSS_INFO);

        initialsButton.addClickListener(e -> resetToInitials());

        upload = new Upload(UploadHandler.inMemory(this::handleUpload));
        upload.setAcceptedMimeTypes("image/*");
        upload.setMaxFiles(1);
        upload.setDropAllowed(false);
        upload.setUploadButton(uploadButton);

        Div actions = new Div(initialsButton, upload);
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
        subtitleSpan.setText(subtitle != null ? subtitle : "");
        subtitleSpan.setVisible(subtitle != null && !subtitle.isEmpty());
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
        initialsButton.setText(text);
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
     * Hides the "Initials" reset button entirely.
     *
     * @return this (fluent)
     */
    public AvatarPicker hideInitialsButton() {
        initialsButton.setVisible(false);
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
     * Restricts the maximum accepted upload file size, in bytes.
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
    }

    private void handleUpload(com.vaadin.flow.server.streams.UploadMetadata metadata, byte[] data) {
        String contentType = metadata.contentType() != null ? metadata.contentType() : "image/png";
        String base64 = Base64.getEncoder().encodeToString(data);
        avatar.setImage("data:" + contentType + ";base64," + base64);
        upload.clearFileList();
        if (onImageUploaded != null) {
            onImageUploaded.run();
        }
    }
}



