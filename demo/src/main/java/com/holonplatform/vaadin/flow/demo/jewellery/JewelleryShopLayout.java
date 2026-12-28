package com.holonplatform.vaadin.flow.demo.jewellery;

import com.holonplatform.vaadin.flow.components.AppearanceMenu;
import com.holonplatform.vaadin.flow.demo.ui.views.IndexView;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.SideNavModel;
import com.iyensoft.vaadin.flow.utils.responsive.MobileNative;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/** Case-study shell; uses the same navigation components as the main demo. */
public final class JewelleryShopLayout extends AppLayout {

    private static final SideNavModel MENU = SideNavModel.builder()
            .group("Atelier jewellery", "icons/nav/folder.svg", g -> g
                    .item("Inventory", JewelleryInventoryView.class, LucideIcon.GRID_2X2)
                    .item("Collection", JewelleryCollectionView.class, LucideIcon.CHART_NO_AXES_COLUMN)
                    .item("Framework demos", IndexView.class, LucideIcon.HOME))
            .build();

    public JewelleryShopLayout() {
        MobileNative.install(this);
        setPrimarySection(Section.DRAWER);
        addToDrawer(Components.appSideNav(MENU).brand("Atelier jewellery"));
        addToNavbar(true, Components.materialAppBar()
                .leading(new DrawerToggle())
                .headline("Atelier jewellery / read-only showcase").actions(AppearanceMenu.create()).build(),
                Components.bottomTabBar()
                        .tab(LucideIcon.GRID_2X2, "Inventory", JewelleryInventoryView.class, "jewellery-inventory")
                        .tab(LucideIcon.CHART_NO_AXES_COLUMN, "Collection", JewelleryCollectionView.class)
                        .exactTab(LucideIcon.HOME, "Demos", IndexView.class));
    }
}
