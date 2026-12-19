package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import com.iyensoft.vaadin.flow.components.Components;
import java.util.Map;

import com.holonplatform.vaadin.flow.demo.data.entity.Product;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Products list: columns, row and key all come from the {@link Product} bean. */
@PageTitle("Products")
@Route(value = "products", layout = DemoMainLayout.class)
public final class ProductsListView extends EntityListView<Product> {

    private final ProductService service;

    public ProductsListView(ProductService service) {
        this.service = service;
    }

    @Override
    protected EntityListBuilder<Product> define() {
        return Components.entityList(Product.class)
                .rows(service::fetch)
                .count(service::count)
                .positionOf(service::positionOf)
                .route(ProductsListView.class)
                .detail(ProductDetailView.class)
                .title("Products")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Catalogue"), new BreadcrumbsItem("Products"))
                        .headline("Products", new Span(total + " total"))
                        .build())
                // your own component above the list, and the phone row declared as data (drawn on the client)
                .banner(() -> new Span("Prices are shown without tax"))
                .on(PhoneListPresentation.<Product>builder().row(ProductsListView::phoneRow).build())
                .create("New product", ProductsNewView.class);
    }

    private static EntityListBuilder.PhoneRow phoneRow(Product p) {
        return new EntityListBuilder.PhoneRow(UIUtils.initials(p.getName()), p.getName(),
                p.getCategory() + " · " + p.getPrice(), "", null);
    }
}
