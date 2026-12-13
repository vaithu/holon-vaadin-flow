package com.holonplatform.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.vaadin.flow.dom.Element;

import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Mixin interface that adds {@link ViewMode}-aware configuration methods to any fluent builder.
 *
 * <p>Added to {@link ComponentConfigurator} as a parent interface, so every builder in the
 * framework inherits these methods automatically — no concrete class changes needed. The active
 * {@link ViewMode}, once set with {@link #viewMode(ViewMode)}, is stored on the component's
 * root element (as the {@code data-view-prefix} attribute already used by {@link ViewMode#applyTo}),
 * so no additional per-builder state is required.</p>
 *
 * <pre>{@code
 * ButtonBuilder.create()
 *     .viewMode(currentViewMode)
 *     .onMobile(b -> b.widthFull().styleName("compact"))
 *     .onDesktop(b -> b.width("240px"))
 *     .onViewMode(ViewMode.TABLET, b -> b.width("160px"))
 *     .build();
 * }</pre>
 *
 * @param <C> the concrete builder type, enabling fluent self-return
 */
public interface ViewModeConfigurable<C extends ComponentConfigurator<C>> {

	/**
	 * Sets the active {@link ViewMode} on this builder's component: tags the root element
	 * with the mode's semantic class (e.g. {@code "vm-mobile"}) and {@code data-view-prefix} attribute.
	 * @param mode the ViewMode to apply (not null)
	 * @return this builder
	 */
	@SuppressWarnings("unchecked")
	default C viewMode(ViewMode mode) {
		Objects.requireNonNull(mode, "ViewMode must be not null");
		C self = (C) this;
		self.elementConfiguration(mode::applyTo);
		return self;
	}

	/**
	 * Sets the active {@link ViewMode} and also adds responsive utility classes (prefixed with
	 * the mode's breakpoint, e.g. {@code "lg:flex-row"}) in one call.
	 * @param mode the ViewMode to apply (not null)
	 * @param baseClasses utility classes to prefix with this mode's breakpoint
	 * @return this builder
	 */
	@SuppressWarnings("unchecked")
	default C viewMode(ViewMode mode, String... baseClasses) {
		Objects.requireNonNull(mode, "ViewMode must be not null");
		C self = (C) this;
		self.elementConfiguration(e -> mode.applyTo(e, baseClasses));
		return self;
	}

	/**
	 * Returns the {@link ViewMode} currently active on this builder's component, if any was set
	 * through {@link #viewMode(ViewMode)}.
	 * @return the active ViewMode, or empty if none was applied yet
	 */
	@SuppressWarnings("unchecked")
	default Optional<ViewMode> getViewMode() {
		C self = (C) this;
		Element[] holder = new Element[1];
		self.elementConfiguration(e -> holder[0] = e);
		return Optional.ofNullable(holder[0]).flatMap(ViewMode::of);
	}

	/**
	 * Applies {@code configure} to this builder only when the active {@link ViewMode} equals
	 * {@code mode}; returns this builder unchanged otherwise.
	 * @param mode the ViewMode to match
	 * @param configure the configurator to apply
	 * @return this builder (configured or unchanged)
	 */
	@SuppressWarnings("unchecked")
	default C onViewMode(ViewMode mode, UnaryOperator<C> configure) {
		return getViewMode().filter(vm -> vm == mode).isPresent() ? configure.apply((C) this) : (C) this;
	}

	/**
	 * Applies {@code configure} to this builder only when the active {@link ViewMode} is one of
	 * {@code modes}; returns this builder unchanged otherwise.
	 * @param configure the configurator to apply
	 * @param modes the candidate ViewModes
	 * @return this builder (configured or unchanged)
	 */
	@SuppressWarnings("unchecked")
	default C onViewMode(UnaryOperator<C> configure, ViewMode... modes) {
		if (modes == null || modes.length == 0) {
			return (C) this;
		}
		Optional<ViewMode> current = getViewMode();
		for (ViewMode mode : modes) {
			if (current.filter(vm -> vm == mode).isPresent()) {
				return configure.apply((C) this);
			}
		}
		return (C) this;
	}

	/**
	 * Applies {@code configure} when the active {@link ViewMode} is mobile ({@link ViewMode#isMobile()})
	 * or when no mode is set; skipped only when a non-mobile mode is active.
	 * @param configure the configurator to apply
	 * @return this builder (configured or unchanged)
	 */
	@SuppressWarnings("unchecked")
	default C onMobile(UnaryOperator<C> configure) {
		Optional<ViewMode> mode = getViewMode();
		return (!mode.isPresent() || mode.get().isMobile()) ? configure.apply((C) this) : (C) this;
	}

	/**
	 * Applies {@code configure} when the active {@link ViewMode} is not mobile or when no mode is
	 * set; skipped only when a mobile mode is active.
	 * @param configure the configurator to apply
	 * @return this builder (configured or unchanged)
	 */
	@SuppressWarnings("unchecked")
	default C onDesktop(UnaryOperator<C> configure) {
		Optional<ViewMode> mode = getViewMode();
		return (!mode.isPresent() || !mode.get().isMobile()) ? configure.apply((C) this) : (C) this;
	}

	/**
	 * Removes the active {@link ViewMode}'s semantic class, data attribute and responsive classes
	 * from this builder's component, if a ViewMode is currently applied.
	 * @return this builder
	 */
	@SuppressWarnings("unchecked")
	default C clearViewMode() {
		C self = (C) this;
		getViewMode().ifPresent(vm -> self.elementConfiguration(vm::removeApplied));
		return self;
	}

}
