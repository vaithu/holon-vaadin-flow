package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import java.util.Map;

import com.holonplatform.vaadin.flow.demo.data.entity.Product;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.vaadin.flow.component.Component;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Products list: columns, row and key all come from the {@link Product} bean. */
@PageTitle("Products")
@Route(value = "products", layout = DemoMainLayout.class)
public final class ProductsListView extends EntityListView<Product> {

    public ProductsListView(ProductService service) {
        super(definition(service));
    }

    static EntityListBuilder<Product> definition(ProductService service) {
        return Components.entityList(Product.class, service)
                .route(ProductsListView.class)
                .detail(ProductDetailView.class)
                .title("Products")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Catalogue"), new BreadcrumbsItem("Products"))
                        .headline("Products", new Span(total + " total"))
                        .build())
                // your own components: a note under the header, and the phone row drawn by you
                .top(() -> new Span("Prices are shown without tax"))
                .phoneComponent(ProductsListView::phoneRow)
                .create("New product", ProductsNewView.class);
    }

    private static Component phoneRow(Product p) {
        Span name = new Span(p.getName());
        name.getStyle().set("font-weight", "600");
        Span meta = new Span(p.getCategory() + " · " + p.getPrice());
        meta.getStyle().set("color", "var(--text-secondary)");
        Div row = new Div(name, meta);
        row.getStyle().set("display", "flex").set("flex-direction", "column");
        return row;
    }
}
