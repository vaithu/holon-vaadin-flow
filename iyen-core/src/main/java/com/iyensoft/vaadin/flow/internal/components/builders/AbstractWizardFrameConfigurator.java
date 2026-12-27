package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.iyensoft.vaadin.flow.components.builders.WizardFrameConfigurator;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.WizardFrame;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.OrderedList;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;

/**
 * Base {@link WizardFrameConfigurator} implementation.
 *
 * <p>Holds all builder state and provides implementations for every configurator method.
 * Subclasses supply the concrete configurator type via {@link #getConfigurator()} and
 * may override {@link #buildWizardFrame()} to customize assembly.</p>
 *
 * @param <C> Concrete configurator type
 */
public abstract class AbstractWizardFrameConfigurator<C extends WizardFrameConfigurator<C>>
        implements WizardFrameConfigurator<C> {

    // ── Builder state ─────────────────────────────────────────────────────────

    protected String title = LocalizationProvider.localize("Wizard", "wizard.title");
    protected final List<WizardFrame.WizardStep> steps = new ArrayList<>();

    protected Component breadcrumb;
    protected Component[] headerActions;
    protected Component[] headerPrefix;
    protected Consumer<MaterialHeader> headerConfig;

    protected Consumer<ButtonBuilder> backBtnConfig;
    protected Consumer<ButtonBuilder> nextBtnConfig;
    protected Consumer<ButtonBuilder> finishBtnConfig;
    protected Consumer<WizardFrame> onFinish;
    protected IntPredicate beforeNext;
    protected IntConsumer onStepChanged;

    private List<Consumer<WizardFrame>> postProcessors;

    // ── Abstract hook ─────────────────────────────────────────────────────────

    /**
     * Returns the concrete configurator instance for fluent chaining.
     *
     * @return this configurator
     */
    protected abstract C getConfigurator();

    // ── WizardFrameConfigurator implementation ────────────────────────────────

    @Override
    public C title(String title) {
        this.title = title != null ? title : LocalizationProvider.localize("Wizard", "wizard.title");
        return getConfigurator();
    }

    @Override
    public C breadcrumb(ListItem... items) {
        if (items != null && items.length > 0) {
            Nav nav = new Nav();
            nav.getElement().setAttribute("aria-label",
                    LocalizationProvider.localize("Breadcrumb", "breadcrumb.aria_label"));
            OrderedList list = new OrderedList();
            list.addClassName(CssClasses.CLASS_WIZARD_FRAME_BREADCRUMB_LIST);
            for (ListItem item : items) {
                if (item != null) {
                    list.add(item);
                }
            }
            nav.add(list);
            this.breadcrumb = nav;
        }
        return getConfigurator();
    }

    @Override
    public C breadcrumb(Breadcrumbs breadcrumb) {
        this.breadcrumb = breadcrumb;
        return getConfigurator();
    }

    @Override
    public C headerActions(Component... components) {
        this.headerActions = components;
        return getConfigurator();
    }

    @Override
    public C headerPrefix(Component... components) {
        this.headerPrefix = components;
        return getConfigurator();
    }

    @Override
    public C configureHeader(Consumer<MaterialHeader> config) {
        this.headerConfig = (this.headerConfig == null) ? config : this.headerConfig.andThen(config);
        return getConfigurator();
    }

    @Override
    public C step(String label, Component content) {
        this.steps.add(new WizardFrame.WizardStep(label, null, content));
        return getConfigurator();
    }

    @Override
    public C step(String label, String nextButtonLabel, Component content) {
        this.steps.add(new WizardFrame.WizardStep(label, nextButtonLabel, content));
        return getConfigurator();
    }

    @Override
    public C backButton(Consumer<ButtonBuilder> config) {
        this.backBtnConfig = config;
        return getConfigurator();
    }

    @Override
    public C nextButton(Consumer<ButtonBuilder> config) {
        this.nextBtnConfig = config;
        return getConfigurator();
    }

    @Override
    public C finishButton(Consumer<ButtonBuilder> config) {
        this.finishBtnConfig = config;
        return getConfigurator();
    }

    @Override
    public C onFinish(Consumer<WizardFrame> onFinish) {
        this.onFinish = onFinish;
        return getConfigurator();
    }

    @Override
    public C beforeNext(IntPredicate guard) {
        this.beforeNext = guard;
        return getConfigurator();
    }

    @Override
    public C onStepChanged(IntConsumer onStepChanged) {
        this.onStepChanged = onStepChanged;
        return getConfigurator();
    }

    // ── Post-processor support ────────────────────────────────────────────────

    /**
     * Registers a callback invoked with the assembled {@link WizardFrame} at the end of
     * {@code build()}, before it is returned. Multiple calls compose in registration order.
     *
     * @param postProcessor consumer called with the built wizard; {@code null} is ignored
     * @return this configurator
     */
    public C withBuildPostProcessor(Consumer<WizardFrame> postProcessor) {
        if (postProcessor != null) {
            if (postProcessors == null) postProcessors = new ArrayList<>();
            postProcessors.add(postProcessor);
        }
        return getConfigurator();
    }

    // ── Protected build helpers ───────────────────────────────────────────────

    /**
     * Assembles and returns a new {@link WizardFrame} from the accumulated state.
     *
     * @return the configured {@link WizardFrame}
     * @throws IllegalStateException if no steps have been configured
     */
    protected WizardFrame buildWizardFrame() {
        if (steps.isEmpty()) {
            throw new IllegalStateException("WizardFrame: at least one step() must be configured");
        }
        WizardFrame frame = new WizardFrame(title, steps, buildHeaderConfig(),
                backBtnConfig, nextBtnConfig, finishBtnConfig,
                onFinish, beforeNext, onStepChanged);
        applyPostProcessors(frame);
        return frame;
    }

    /**
     * Applies all registered post-processors to the given frame.
     *
     * @param frame the assembled wizard frame
     */
    protected void applyPostProcessors(WizardFrame frame) {
        if (postProcessors != null) {
            postProcessors.forEach(pp -> pp.accept(frame));
        }
    }

    private Consumer<MaterialHeader> buildHeaderConfig() {
        Consumer<MaterialHeader> config = null;
        if (breadcrumb != null) {
            final Component b = breadcrumb;
            config = h -> h.setBreadcrumbs(b);
        }
        if (headerPrefix != null && headerPrefix.length > 0) {
            final Component[] prefix = headerPrefix;
            config = andThen(config, h -> h.addToLeading(prefix));
        }
        if (headerActions != null && headerActions.length > 0) {
            final Component[] actions = headerActions;
            config = andThen(config, h -> h.addToTrailing(actions));
        }
        if (headerConfig != null) {
            config = andThen(config, headerConfig);
        }
        return config;
    }

    private static Consumer<MaterialHeader> andThen(Consumer<MaterialHeader> existing, Consumer<MaterialHeader> next) {
        return existing == null ? next : existing.andThen(next);
    }
}
