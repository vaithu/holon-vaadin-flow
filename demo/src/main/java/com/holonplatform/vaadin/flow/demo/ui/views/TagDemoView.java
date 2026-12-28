package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Tag;
import com.holonplatform.vaadin.flow.components.utils.Color;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.iyensoft.vaadin.flow.components.Responsive;


/**
 * Demo page for the {@link Tag} component.
 *
 * <p>Covers:
 * <ol>
 *   <li>Simple text tags (all Color.Text variants)</li>
 *   <li>With LucideIcon icon prefix</li>
 *   <li>With LucideIcon prefix</li>
 *   <li>With Avatar prefix</li>
 *   <li>Semantic status chips (Active, Warning, Error, Neutral)</li>
 *   <li>Tag cloud / multi-tag layout</li>
 * </ol>
 */
@PageTitle("Tag – Holon Demo")
@Route(value = "tag", layout = DemoMainLayout.class)
public class TagDemoView extends Div {

    public TagDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("Tag");

        var desc = new Paragraph(
                "A compact label/badge chip rendered as a <span>. " +
                "Supports an optional prefix slot (icon, avatar, or any component) " +
                "and a Color.Text colour class. " +
                "Ideal for status labels, category badges, and multi-value filters.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(textColorsExample());
        examples.add(withIconExample());
        examples.add(withAvatarExample());
        examples.add(statusChipsExample());
        examples.add(tagCloudExample());

        add(title, desc, examples);
    }

    // ── Example builders ────────────────────────────────────────────────────

    private DemoExample textColorsExample() {
        var row = new Div();
        row.addClassName(CssClasses.CLASS_TAG_ROW);

        for (Color.Text color : Color.Text.values()) {
            String label = color.name().charAt(0)
                    + color.name().substring(1).toLowerCase().replace("_", " ");
            var tag = new Tag((com.vaadin.flow.component.Component) null, label, color);
            row.add(tag);
        }

        return new DemoExample("All Color.Text Variants", row, """
                // Text colour is driven by a CSS class from Color.Text enum.
                new Tag("Header",  Color.Text.HEADER);
                new Tag("Body",    Color.Text.BODY);
                new Tag("Primary", Color.Text.PRIMARY);
                new Tag("Error",   Color.Text.ERROR);
                new Tag("Success", Color.Text.SUCCESS);
                // … and all other Color.Text values
                """);
    }

    private DemoExample withIconExample() {
        var row = new Div();
        row.addClassName(CssClasses.CLASS_TAG_ROW);

        row.add(new Tag(LucideIcon.CHECK_CIRCLE, "Verified",   Color.Text.SUCCESS));
        row.add(new Tag(LucideIcon.TRIANGLE_ALERT,      "Deprecated", Color.Text.ERROR));
        row.add(new Tag(LucideIcon.CIRCLE_ALERT, "Preview", Color.Text.PRIMARY));
        row.add(new Tag(LucideIcon.STAR,         "Featured",   Color.Text.HEADER));
        row.add(new Tag(LucideIcon.LOCK,         "Private",    Color.Text.SECONDARY));
        row.add(new Tag(LucideIcon.TAG,          "Beta",       Color.Text.TERTIARY));

        return new DemoExample("With LucideIcon Prefix", row, """
                // Pass a LucideIcon enum value as the icon prefix.
                new Tag(LucideIcon.CHECK_CIRCLE, "Verified",   Color.Text.SUCCESS);
                new Tag(LucideIcon.TRIANGLE_ALERT,      "Deprecated", Color.Text.ERROR);
                new Tag(LucideIcon.CIRCLE_ALERT, "Preview", Color.Text.PRIMARY);
                new Tag(LucideIcon.LOCK,         "Private",    Color.Text.SECONDARY);
                """);
    }

    private DemoExample withAvatarExample() {
        var row = new Div();
        row.addClassName(CssClasses.CLASS_TAG_ROW);

        var alice = new Avatar("Alice Smith");
        row.add(new Tag(alice, "Alice Smith", Color.Text.HEADER));

        var bob = new Avatar("Bob Brown");
        row.add(new Tag(bob, "Bob Brown", Color.Text.SECONDARY));

        var carol = new Avatar("Carol White");
        row.add(new Tag(carol, "Carol White", Color.Text.BODY));

        return new DemoExample("With Avatar Prefix", row, """
                // An Avatar component is recognised and gets the tag__avatar CSS class.
                Avatar avatar = new Avatar("Alice Smith");
                new Tag(avatar, "Alice Smith", Color.Text.HEADER);
                """);
    }

    private DemoExample statusChipsExample() {
        var row = new Div();
        row.addClassName(CssClasses.CLASS_TAG_ROW);

        // Status chips using semantic modifier classes for background colour
        record Status(String label, LucideIcon icon, Color.Text color, String modifier) {}
        var statuses = java.util.List.of(
                new Status("Active",      LucideIcon.CHECK_CIRCLE, Color.Text.SUCCESS,   CssClasses.CLASS_TAG_SUCCESS),
                new Status("Pending",     LucideIcon.CLOCK,        Color.Text.PRIMARY,   CssClasses.CLASS_TAG_INFO),
                new Status("Warning",     LucideIcon.TRIANGLE_ALERT,      Color.Text.ERROR,     CssClasses.CLASS_TAG_WARNING),
                new Status("Inactive",    LucideIcon.X,        Color.Text.SECONDARY, CssClasses.CLASS_TAG_NEUTRAL),
                new Status("Processing",  LucideIcon.REFRESH_CW,      Color.Text.PRIMARY,   CssClasses.CLASS_TAG_INFO),
                new Status("Archived",    LucideIcon.INBOX,        Color.Text.TERTIARY,  CssClasses.CLASS_TAG_NEUTRAL)
        );

        for (var s : statuses) {
            var tag = new Tag(s.icon(), s.label(), s.color());
            tag.addClassName(s.modifier());
            row.add(tag);
        }

        return new DemoExample("Semantic Status Chips", row, """
                // Combine Color.Text with a semantic background modifier.
                Tag active = new Tag(LucideIcon.CHECK_CIRCLE, "Active", Color.Text.SUCCESS);
                active.addClassName(CssClasses.CLASS_TAG_SUCCESS);

                Tag pending = new Tag(LucideIcon.CLOCK, "Pending", Color.Text.PRIMARY);
                pending.addClassName(CssClasses.CLASS_TAG_INFO);

                Tag warning = new Tag(LucideIcon.TRIANGLE_ALERT, "Warning", Color.Text.ERROR);
                warning.addClassName(CssClasses.CLASS_TAG_WARNING);
                """);
    }

    private DemoExample tagCloudExample() {
        var cloud = new Div();
        cloud.addClassName(CssClasses.CLASS_TAG_ROW);
        var topics = new String[][]{
                {"Java",        "HEADER"},
                {"Spring Boot", "PRIMARY"},
                {"Vaadin",      "SUCCESS"},
                {"JPA",         "SECONDARY"},
                {"REST API",    "BODY"},
                {"Docker",      "TERTIARY"},
                {"Kubernetes",  "PRIMARY"},
                {"CI/CD",       "SECONDARY"},
                {"PostgreSQL",  "HEADER"},
                {"Redis",       "ERROR"},
                {"GraphQL",     "SUCCESS"},
                {"TypeScript",  "PRIMARY"}
        };

        for (var t : topics) {
            Color.Text color = Color.Text.valueOf(t[1]);
            var tag = new Tag((com.vaadin.flow.component.Component) null, t[0], color);
            cloud.add(tag);
        }

        return new DemoExample("Tag Cloud", cloud, """
                // Plain text tags in a wrapping flex container make a tag cloud.
                for (String topic : topics) {
                    cloud.add(new Tag(topic, Color.Text.SECONDARY));
                }
                // cloud CSS: display: flex; flex-wrap: wrap; gap: 0.5rem;
                """);
    }
}



