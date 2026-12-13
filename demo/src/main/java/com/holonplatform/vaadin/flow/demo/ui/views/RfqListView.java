package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;
import java.util.Map;

import com.holonplatform.vaadin.flow.demo.data.entity.RequestForQuotation;
import com.holonplatform.vaadin.flow.demo.data.service.RfqService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaMetric;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Requests for quotation. The framework's {@link EntityListBuilder} provides the responsive phone and desktop
 * layouts; this class only declares what is specific to RFQs.
 */
@PageTitle("RFQ")
@Route(value = "rfq", layout = DemoMainLayout.class)
public final class RfqListView extends EntityListView<RequestForQuotation> {

    /** One status-to-colour declaration for the pill, badge and tag. */
    static final Map<String, AccentColor> STATUS_TONES = Map.of(RequestForQuotation.STATUS_SENT, AccentColor.INFO,
            RequestForQuotation.STATUS_QUOTE_RECEIVED, AccentColor.WARNING);   // Draft: neutral

    static final String PERM_UPDATE = AccessPolicy.key("rfq", AccessPolicy.UPDATE);

    public RfqListView(RfqService service) {
        super(definition(service));
    }

    /** Shared with the detail (master pane) and the form (back target). */
    static EntityListBuilder<RequestForQuotation> definition(RfqService service) {
        return Components.entityList(RequestForQuotation.class, service)
                .route(RfqListView.class)
                .detail(RfqDetailView.class)
                .title("Requests for quotation")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Purchasing", IndexView.class),
                                new BreadcrumbsItem("RFQ"))
                        .headline("Requests for quotation", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .filter("All", null)
                .filter("Draft", RfqService.STATUS.eq(RequestForQuotation.STATUS_DRAFT))
                .filter("Sent", RfqService.STATUS.eq(RequestForQuotation.STATUS_SENT))
                .filter("Quote received", RfqService.STATUS.eq(RequestForQuotation.STATUS_QUOTE_RECEIVED))
                .stats(() -> stats(service))
                .columns("number", "title", "supplierName", "status")
                .searchPrompt("Search by number, title or supplier…")
                .phoneSearchPrompt("Search by number, title or supplier…")
                .mediaRows(r -> MediaRow.avatar(UIUtils.initials(r.getSupplierName()), r.getTitle(),
                        r.getNumber() + " · " + r.getSupplierName(), r.getStatus(), STATUS_TONES.get(r.getStatus()),
                        List.of(new MediaMetric("Budget", UIUtils.formatMoneyWhole(r.getBudget(), r.getCurrency())),
                                new MediaMetric("Respond by", UIUtils.formatDateShort(r.getResponseDeadline())))),
                        MediaPresentation.THUMBNAIL)
                .resultLabel("requests")
                .sortOption("Newest", RfqService.NUMBER.desc())
                .sortOption("Title", RfqService.TITLE.asc())
                .sortOption("Supplier", RfqService.SUPPLIER.asc())
                .layout(l -> l.title().search().filters().caption().rows())
                .masterRow(r -> new MasterRow(r.getTitle(), r.getNumber() + " · " + r.getSupplierName(), null, null,
                        r.getStatus(), STATUS_TONES.get(r.getStatus())))
                .idOf(RequestForQuotation::getId)
                .bulkAction(VaadinIcon.PAPERPLANE, "Mark as sent",
                        r -> RequestForQuotation.STATUS_DRAFT.equals(r.getStatus()),
                        rows -> rows.forEach(r -> {
                            r.setStatus(RequestForQuotation.STATUS_SENT);
                            service.save(r);
                        }))
                .requires(PERM_UPDATE)
                .create("New RFQ", RfqFormView.definition(service));
    }

    private static String summary(RfqService s) {
        return count(s, RequestForQuotation.STATUS_SENT) + " awaiting reply · "
                + count(s, RequestForQuotation.STATUS_QUOTE_RECEIVED) + " quotes received · "
                + count(s, RequestForQuotation.STATUS_DRAFT) + " drafts";
    }

    private static long count(RfqService s, String status) {
        return s.count("RfqService.STATUS.eq(" + status + ")", RfqService.STATUS.eq(status));
    }

    private static Component stats(RfqService s) {
        return Responsive.statRow(
                tile("All", String.valueOf(s.count(null)), "requests", null),
                tile("Awaiting reply", String.valueOf(count(s, RequestForQuotation.STATUS_SENT)), "sent to suppliers",
                        AccentColor.WARNING),
                tile("Quotes received", String.valueOf(count(s, RequestForQuotation.STATUS_QUOTE_RECEIVED)),
                        "to compare", AccentColor.SUCCESS),
                tile("Drafts", String.valueOf(count(s, RequestForQuotation.STATUS_DRAFT)), "not sent yet",
                        AccentColor.INFO)).build();
    }

    private static Component tile(String label, String value, String detail, AccentColor accent) {
        var tile = Components.highlight(label, value).details(new Span(detail));
        if (accent != null) {
            tile.accentColor(accent);
        }
        return tile.build();
    }
}
