package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.holonplatform.vaadin.flow.demo.data.entity.Product;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** New product: the fields, labels and required markers all come from the {@link Product} bean. */
@PageTitle("New product")
@Route(value = "products-new", layout = DemoMainLayout.class)
public final class ProductsNewView extends EntityFormView<Product> {

    private final ProductService service;

    public ProductsNewView(ProductService service) {
        this.service = service;
    }

    @Override
    protected EntityFormBuilder<Product> define() {
        return Components.entityForm(Product.class, Product::new)
                .entityLabel("product")
                .returnToList("Products", ProductsListView.class)
                .saveEntity(p -> {
                    service.save(p);
                    return null;
                });
    }
}
