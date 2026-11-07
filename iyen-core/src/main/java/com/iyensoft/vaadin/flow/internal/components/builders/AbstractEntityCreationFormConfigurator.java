package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;

import com.iyensoft.vaadin.flow.components.builders.EntityCreationFormConfigurator;
import com.iyensoft.vaadin.flow.components.EntityCreationForm;
import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.components.StickyActionBar;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;
import com.vaadin.flow.component.shared.HasTooltip;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Base {@link EntityCreationFormConfigurator} implementation.
 *
 * @param <C> Concrete configurator type
 */
public abstract class AbstractEntityCreationFormConfigurator<C extends EntityCreationFormConfigurator<C>>
        extends AbstractComponentConfigurator<EntityCreationForm, C>
        implements EntityCreationFormConfigurator<C> {

    private static final Log log = LogFactory.getLog(AbstractEntityCreationFormConfigurator.class);
    private final List<BreadcrumbsItem> breadcrumbItems = new ArrayList<>();
    private String title;
    private String subtitle;
    private Component subtitleComponent;
    private String badge;
    private final List<Component> headerActions = new ArrayList<>();
    private final List<FormStepCard> steps = new ArrayList<>();
    private String statusText;
    private StickyActionBar.Variant statusVariant = StickyActionBar.Variant.SUCCESS;
    private String progressLabel;
    private int progressPercent = 0;
    private boolean hasProgress = false;
    private final List<Component> barActions = new ArrayList<>();
    private boolean sticky = false;

    public AbstractEntityCreationFormConfigurator(EntityCreationForm component) {
        super(component);
    }

    @Override
    public C breadcrumb(BreadcrumbsItem... breadcrumbItems) {
        if (breadcrumbItems != null) {
            for (BreadcrumbsItem item : breadcrumbItems) {
                if (item != null) this.breadcrumbItems.add(item);
            }
        }
        return getConfigurator();
    }

    @Override
    public C title(String title) {
        this.title = title;
        return getConfigurator();
    }

    @Override
    public C subtitle(String subtitle) {
        this.subtitle = subtitle;
        this.subtitleComponent = null;
        return getConfigurator();
    }

    @Override
    public C subtitle(Component component) {
        this.subtitleComponent = component;
        this.subtitle = null;
        return getConfigurator();
    }

    @Override
    public C badge(String badgeText) {
        this.badge = badgeText;
        return getConfigurator();
    }

    @Override
    public C headerAction(Component... components) {
        if (components != null) {
            getViewMode().ifPresentOrElse(viewMode -> {
                log.info("The viewmode is " + viewMode);
                System.out.println(viewMode);
                if (viewMode == ViewMode.MOBILE) {
                    headerActions.add(buildOverflowMenu(components));
                } else {
                    for (Component c : components) {
                        if (c != null) headerActions.add(c);
                    }
                }
            }, () -> {
                for (Component c : components) {
                    if (c != null) headerActions.add(c);
                }
            });
        }
        return getConfigurator();
    }

    /**
     * Collapses the given header action components behind a single
     * vertical-ellipsis overflow {@link MenuBar}, suitable for narrow/mobile
     * layouts. Each {@link Button} is converted into a proper, focusable and
     * screen-reader friendly {@link com.vaadin.flow.component.contextmenu.MenuItem},
     * delegating its click to the original button's click handler(s).
     * <p>
     * A {@link MenuBar} with a dedicated icon-only trigger is used instead of a
     * {@link com.vaadin.flow.component.contextmenu.ContextMenu}, per Vaadin's own
     * guidance: Context Menu is meant for targets with no dedicated trigger (e.g.
     * right-click on a Grid row), while a Menu Bar should be used when there is a
     * dedicated overflow button, as is the case here.
     * </p>
     * <p>
     * The returned {@link MenuBar} carries the {@code hdr-overflow-menu} class name
     * and the {@code hdr-overflow} theme name — the latter is propagated by Vaadin
     * down onto the internal {@code vaadin-menu-bar-button}, giving
     * {@code entity-creation-form.css} / {@code material-header.css} a stable,
     * collision-free hook to render it as a compact circular icon button pinned to
     * the top-right corner of the page header, instead of the unstyled default.
     * </p>
     *
     * @param components The components to collapse (typically {@link Button}s)
     * @return A {@link MenuBar} component acting as the overflow trigger
     */
    private Component buildOverflowMenu(Component[] components) {
        MenuBar menuBar = com.holonplatform.vaadin.flow.components.utils.CoreUIUtils.localizeMenuBar(new MenuBar());
        menuBar.addClassName("hdr-overflow-menu");
        menuBar.addThemeVariants(MenuBarVariant.LUMO_TERTIARY_INLINE, MenuBarVariant.LUMO_ICON);
        menuBar.addThemeName("hdr-overflow");
        var overflow = menuBar.addItem(VaadinIcon.ELLIPSIS_V.create());
        overflow.setAriaLabel("More actions");
        var subMenu = overflow.getSubMenu();
        for (Component c : components) {
            if (c instanceof Button button) {
                String label = button.getText();
                if (label == null || label.isBlank()) {
                    label = button.getAriaLabel().orElse("Action");
                }
                var item = (button.getIcon() instanceof Icon icon)
                        ? subMenu.addItem(icon, ignored -> button.click())
                        : subMenu.addItem(label, ignored -> button.click());
                if (button.getIcon() instanceof Icon && item.getText() == null) {
                    item.add(label);
                }
                item.setEnabled(button.isEnabled());
            } else if (c != null) {
                // Non-button components are embedded as-is: best-effort fallback,
                // kept focusable/accessible is not guaranteed for arbitrary components.
                subMenu.addItem(c);
            }
        }
        return menuBar;
    }

    @Override
    public C step(FormStepCard card) {
        if (card != null) steps.add(card);
        return getConfigurator();
    }

    @Override
    public C steps(FormStepCard... cards) {
        if (cards != null) {
            for (FormStepCard card : cards) {
                if (card != null) steps.add(card);
            }
        }
        return getConfigurator();
    }

    @Override
    public C status(String text, StickyActionBar.Variant variant) {
        this.statusText    = text;
        this.statusVariant = variant != null ? variant : StickyActionBar.Variant.SUCCESS;
        return getConfigurator();
    }

    @Override
    public C progress(String label, int percent) {
        this.progressLabel   = label;
        this.progressPercent = percent;
        this.hasProgress     = true;
        return getConfigurator();
    }

    @Override
    public C barAction(Component... components) {
        if (components != null) {
            for (Component c : components) {
                if (c != null) barActions.add(c);
            }
        }
        return getConfigurator();
    }

    @Override
    public C sticky(boolean sticky) {
        this.sticky = sticky;
        return getConfigurator();
    }

    /**
     * Applies all accumulated state to the {@link EntityCreationForm} component.
     * Must be called from {@code build()} in concrete builder implementations.
     */
    protected void applyState() {
        EntityCreationForm form = getComponent();
        if (title != null) form.setHeader(title);
        if (subtitleComponent != null) {
            form.setSubtitle(subtitleComponent);
        } else if (subtitle != null) {
            form.setSubtitle(subtitle);
        }
        if (badge != null && !badge.isBlank()) {
            form.setDraftBadge(badge);
        }
        if (!breadcrumbItems.isEmpty()) {
            form.setBreadcrumbItems(breadcrumbItems);
        }
        if (!headerActions.isEmpty()) {
            form.setPageHeaderActions(headerActions);
        }
        for (FormStepCard step : steps) {
            form.addStep(step);
        }
        if (statusText != null) {
            form.setStatus(statusText, statusVariant);
        }
        if (hasProgress && progressLabel != null) {
            form.setProgress(progressLabel, progressPercent);
        }
        if (!barActions.isEmpty()) {
            form.addBarAction(barActions.toArray(Component[]::new));
        }
        form.setSticky(sticky);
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
}
