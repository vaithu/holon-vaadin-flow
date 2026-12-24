package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.holonplatform.vaadin.flow.demo.data.entity.Product;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Product detail: the product header and sections are declared here; the screen is the framework's. */
@PageTitle("Product")
@Route(value = "product-detail", layout = DemoMainLayout.class)
public final class ProductDetailView extends EntityDetailView<Product> {

    private final ProductService service;

    public ProductDetailView(ProductService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<Product> define() {
        return Components.entityDetail(new ProductsListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Products")
                .breadcrumbPrefix("Catalogue", "Products")
                .header(p -> Components.materialHeader()
                        .media(Components.avatar(p.getName()).build())
                        .headline(p.getName())
                        .subtitle(new Span(p.getCategory() + " · " + p.getPrice()))
                        .tags(Components.statusBadge(p.isActive() ? "Active" : "Inactive",
                                p.isActive() ? StatusBadge.Variant.SUCCESS : StatusBadge.Variant.DEFAULT))
                        .build())
                // your own components: a panel among the sections, and free content below them
                // a trailing button in the panel header, built for the product on display
                .panel("Pricing", p -> new Span("List price " + p.getPrice() + " · " + p.getCategory()),
                        (p, header) -> header.actions(Components.button().text("Edit price").icon(LucideIcon.EDIT)
                                .tertiary()
                                .withClickListener(e -> Notification.show("Edit price of " + p.getName())).build()))
                .detailBody(p -> new Span("Created " + UIUtils.ago(p.getCreatedDate())))
                // tabs with your own content: the first tab is the overview above
                .tab("Activity", p -> new Span("No recent activity for " + p.getName()))
                .tab("Notes", p -> new Span("No notes yet"));
    }
}
