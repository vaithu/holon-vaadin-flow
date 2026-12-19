package com.holonplatform.vaadin.flow.demo.jewellery;

import com.holonplatform.vaadin.flow.components.AppearanceMenu;
import com.holonplatform.vaadin.flow.demo.ui.views.IndexView;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.SideNavModel;
import com.iyensoft.vaadin.flow.utils.responsive.MobileNative;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.icon.VaadinIcon;

/** Case-study shell; uses the same navigation components as the main demo. */
public final class JewelleryShopLayout extends AppLayout {

    private static final SideNavModel MENU = SideNavModel.builder()
            .group("Atelier jewellery", "icons/nav/folder.svg", g -> g
                    .item("Inventory", JewelleryInventoryView.class, VaadinIcon.GRID_BIG)
                    .item("Collection", JewelleryCollectionView.class, VaadinIcon.CHART)
                    .item("Framework demos", IndexView.class, VaadinIcon.HOME))
            .build();

    public JewelleryShopLayout() {
        MobileNative.install(this);
        setPrimarySection(Section.DRAWER);
        addToDrawer(Components.appSideNav(MENU).brand("Atelier jewellery"));
        addToNavbar(true, Components.materialAppBar()
                .leading(new DrawerToggle())
                .headline("Atelier jewellery / read-only showcase").actions(AppearanceMenu.create()).build(),
                Components.bottomTabBar()
                        .tab(VaadinIcon.GRID_BIG, "Inventory", JewelleryInventoryView.class, "jewellery-inventory")
                        .tab(VaadinIcon.CHART, "Collection", JewelleryCollectionView.class)
                        .exactTab(VaadinIcon.HOME, "Demos", IndexView.class));
    }
}
