package com.holonplatform.vaadin.flow.demo.ui.views;

import static com.holonplatform.vaadin.flow.demo.ui.views.CrmUi.MONEY;
import static com.holonplatform.vaadin.flow.demo.ui.views.CrmUi.nz;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import com.holonplatform.vaadin.flow.demo.data.entity.Quotation;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;

/** Formatting and tones shared by the quotation views. */
final class QuotationsUi {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    private QuotationsUi() {
    }

    static String day(LocalDate date) {
        return date == null ? "—" : DAY.format(date);
    }

    static String shortDay(LocalDate date) {
        return date == null ? "—" : SHORT_DAY.format(date);
    }

    static String money(BigDecimal value) {
        return MONEY.format(nz(value));
    }

    /** Whole euros for a phone row, where the cents only take room from the customer name. */
    static String wholeMoney(BigDecimal value) {
        return String.format(Locale.GERMANY, "%,.0f €", nz(value));
    }

    static AccentColor tone(Quotation q) {
        return switch (q.getStatus()) {
        case Quotation.STATUS_ACCEPTED -> AccentColor.SUCCESS;
        case Quotation.STATUS_SENT -> AccentColor.INFO;
        case Quotation.STATUS_REJECTED -> AccentColor.ERROR;
        case Quotation.STATUS_EXPIRED -> AccentColor.WARNING;
        default -> null;
        };
    }

    /** Days left to accept: negative once expired. */
    static long daysLeft(Quotation q) {
        return LocalDate.now().until(q.getValidUntil(), java.time.temporal.ChronoUnit.DAYS);
    }

    /** The validity line of a row: "valid until 12 Dec", "expires in 3 days", "expired". */
    static String validity(Quotation q) {
        if (!Quotation.STATUS_SENT.equals(q.getStatus()) && !Quotation.STATUS_DRAFT.equals(q.getStatus())) {
            return q.getStatus().toLowerCase(Locale.ROOT);
        }
        long left = daysLeft(q);
        if (left <= 7 && left >= 0 && Quotation.STATUS_SENT.equals(q.getStatus())) {
            return left == 0 ? "expires today" : "expires in " + left + "d";
        }
        return "until " + shortDay(q.getValidUntil());
    }

    /** Tone of the amount on a phone row: the outcome colours it, an expiring offer is flagged. */
    static AccentColor amountTone(Quotation q) {
        if (Quotation.STATUS_SENT.equals(q.getStatus()) && daysLeft(q) <= 7) {
            return AccentColor.WARNING;
        }
        return switch (q.getStatus()) {
        case Quotation.STATUS_ACCEPTED -> AccentColor.SUCCESS;
        case Quotation.STATUS_REJECTED, Quotation.STATUS_EXPIRED -> AccentColor.ERROR;
        default -> null;
        };
    }

    static String pillColor(String status) {
        return switch (status) {
        case Quotation.STATUS_ACCEPTED -> "green";
        case Quotation.STATUS_REJECTED -> "red";
        case Quotation.STATUS_EXPIRED -> "gold";
        case Quotation.STATUS_SENT -> "blue";
        default -> "grey";
        };
    }
}
