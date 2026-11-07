package com.holonplatform.vaadin.flow.demo.ui.views;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.MobileDetail.Tone;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Formatting and small building blocks shared by the CRM customer views.
 */
final class CrmUi {

    static final NumberFormat MONEY = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    private CrmUi() {
    }

    static BigDecimal nz(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    /** 14810 becomes 14.8K, 1840000 becomes 1.84M. */
    static String compact(BigDecimal value) {
        double v = nz(value).doubleValue();
        if (v >= 1_000_000) {
            return String.format(Locale.ROOT, "€%.2fM", v / 1_000_000);
        }
        if (v >= 1_000) {
            return String.format(Locale.ROOT, "€%.1fK", v / 1_000);
        }
        return String.format(Locale.ROOT, "€%.0f", v);
    }

    static String initials(String name) {
        String[] parts = name.trim().split("\\s+");
        return parts.length > 1 ? ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase()
                : name.substring(0, Math.min(2, name.length())).toUpperCase();
    }

    static String ago(Instant instant) {
        if (instant == null) {
            return "—";
        }
        Duration d = Duration.between(instant, Instant.now());
        if (d.toHours() < 1) {
            return Math.max(1, d.toMinutes()) + "m ago";
        }
        if (d.toHours() < 24) {
            return d.toHours() + "h ago";
        }
        if (d.toDays() == 1) {
            return "Yesterday";
        }
        return d.toDays() < 14 ? d.toDays() + "d ago" : d.toDays() / 7 + "w ago";
    }

    static Tone tone(Customer c) {
        return switch (c.getStatus()) {
        case Customer.STATUS_ACTIVE -> Tone.SUCCESS;
        case Customer.STATUS_CHURN_RISK -> Tone.DANGER;
        case Customer.STATUS_TRIAL -> Tone.WARNING;
        default -> Tone.INFO;
        };
    }

    /** Tone of the amount on a phone row: overdue accounts are flagged. */
    static Tone amountTone(Customer c) {
        return c.getOverdueDays() > 0 ? Tone.DANGER : Tone.NEUTRAL;
    }

    static String amountText(Customer c) {
        return nz(c.getOpenAr()).signum() == 0 ? "Settled" : MONEY.format(nz(c.getOpenAr()));
    }

    static Span tag(String text, Tone tone) {
        return MobileDetail.tag(text, tone);
    }

    static Component tabBar() {
        return MobileDetail.tabBar()
                .tab(VaadinIcon.HOME_O, "Home", false, null)
                .tab(VaadinIcon.USERS, "Customers", true, null)
                .tab(VaadinIcon.CUBE, "Orders", false, null)
                .build();
    }

    static Component iconButton(VaadinIcon icon, String label) {
        return Components.button().icon(icon).tertiary().ariaLabel(label).build();
    }
}
