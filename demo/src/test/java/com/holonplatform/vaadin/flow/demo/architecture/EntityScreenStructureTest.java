package com.holonplatform.vaadin.flow.demo.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * Enforces the entity-screen structure of the {@code entity-views} skill. A screen that is not declared with the
 * screen builders fails the build; there is no review step to forget.
 *
 * <p>
 * Scope is every class that extends {@code EntityListView}, {@code EntityDetailView} or {@code EntityFormView}, plus
 * every class whose name says it is one of those screens ({@code *ListView}, {@code *DetailView}, {@code *FormView},
 * {@code *NewView}) but is hand-built. {@link #LEGACY} is the frozen list of screens that predate the rules. It may
 * only shrink: an entry that now conforms fails the build until it is removed, and a new screen can never be added to
 * it.
 */
class EntityScreenStructureTest {

    private static final String ROOT = "com.holonplatform.vaadin.flow.demo";
    private static final String LIST_BASE = "com.iyensoft.vaadin.flow.internal.components.entity.EntityListView";
    private static final String DETAIL_BASE = "com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView";
    private static final String FORM_BASE = "com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView";

    private static final Set<String> RAW_LAYOUTS = Set.of("com.vaadin.flow.component.orderedlayout.VerticalLayout",
            "com.vaadin.flow.component.orderedlayout.HorizontalLayout",
            "com.vaadin.flow.component.orderedlayout.FlexLayout", "com.vaadin.flow.component.html.Div",
            "com.vaadin.flow.component.formlayout.FormLayout", "com.vaadin.flow.component.grid.Grid",
            "com.vaadin.flow.component.splitlayout.SplitLayout");

    /** Calls every list definition must make. */
    private static final Set<String> LIST_REQUIRED = Set.of("entityList", "route", "detail", "header", "stats",
            "searchPrompt", "mediaRows", "resultLabel", "sortOption", "layout", "idOf", "bulkAction",
            "requires", "create");

    /** Calls every detail definition must make; {@code panel} must be called at least twice. */
    private static final Set<String> DETAIL_REQUIRED = Set.of("entityDetail", "entityLookup", "initialEntity",
            "breadcrumbPrefix", "masterHeading", "header", "heroStrip", "overviewTabLabel", "tab",
            "editFormDefinition");

    /** Calls every form definition must make. */
    private static final Set<String> FORM_REQUIRED = Set.of("of", "resource", "load", "pages", "save", "formStep");

    /** Screens that predate the rules. Do not add to this set. Fix the screen and delete its line. */
    private static final Set<String> LEGACY = Set.of(
            "com.holonplatform.vaadin.flow.demo.jewellery.JewelleryCollectionView",
            "com.holonplatform.vaadin.flow.demo.jewellery.JewelleryInventoryView",
            "com.holonplatform.vaadin.flow.demo.jewellery.JewelleryItemView",
            "com.holonplatform.vaadin.flow.demo.ui.formmode.ContactDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.formmode.ContactsListView",
            "com.holonplatform.vaadin.flow.demo.ui.formmode.EmployeeDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.formmode.EmployeeFormView",
            "com.holonplatform.vaadin.flow.demo.ui.formmode.EmployeesListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.BillsMasterDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.CustomerMasterDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.CustomersDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.CustomersNewView",
            "com.holonplatform.vaadin.flow.demo.ui.views.DeniedEntityListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.EmptyEntityDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.EmptyEntityListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.FailingEntityListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.InvoiceDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.InvoicesListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.InvoicesNewView",
            "com.holonplatform.vaadin.flow.demo.ui.views.OrdersMasterDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.PayrollDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.PayrollListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.ProductDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.ProductsListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.ProductsNewView",
            "com.holonplatform.vaadin.flow.demo.ui.views.QuotationDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.QuotationsListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SalesInvoiceDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SalesInvoicesListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SalesInvoicesNewView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SalesOrderDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SalesOrderNewView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SalesOrdersListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SupplierDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SuppliersListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.SuppliersNewView",
            "com.holonplatform.vaadin.flow.demo.ui.views.TimesheetDetailView",
            "com.holonplatform.vaadin.flow.demo.ui.views.TimesheetsListView",
            "com.holonplatform.vaadin.flow.demo.ui.views.TimesheetsNewView");

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    @Test
    void entityScreensFollowTheSkillStructure() {
        Map<String, List<String>> violations = new TreeMap<>();
        for (JavaClass c : classes) {
            if (c.isInterface() || c.isAnonymousClass() || c.isMemberClass() || c.isEnum()) {
                continue;
            }
            Kind kind = kindOf(c);
            if (kind == null) {
                continue;
            }
            List<String> found = check(c, kind);
            if (!found.isEmpty()) {
                violations.put(c.getName(), found);
            }
        }

        List<String> newDefects = new ArrayList<>();
        violations.forEach((name, found) -> {
            if (!LEGACY.contains(name)) {
                newDefects.add(name + "\n    - " + String.join("\n    - ", found));
            }
        });
        assertThat(newDefects)
                .as("Entity screens must be declared with the builders (see .claude/skills/entity-views/SKILL.md)")
                .isEmpty();

        Set<String> fixed = new TreeSet<>(LEGACY);
        fixed.removeAll(violations.keySet());
        assertThat(fixed).as("These LEGACY screens now conform: delete them from LEGACY").isEmpty();
    }

    private enum Kind {
        LIST(LIST_BASE, "EntityListBuilder", LIST_REQUIRED),
        DETAIL(DETAIL_BASE, "EntityDetailBuilder", DETAIL_REQUIRED),
        FORM(FORM_BASE, "EntityFormDefinition", FORM_REQUIRED);

        final String base;
        final String definitionReturn;
        final Set<String> required;

        Kind(String base, String definitionReturn, Set<String> required) {
            this.base = base;
            this.definitionReturn = definitionReturn;
            this.required = required;
        }
    }

    private static Kind kindOf(JavaClass c) {
        for (Kind k : Kind.values()) {
            if (c.isAssignableTo(k.base) && !c.getName().equals(k.base)) {
                return k;
            }
        }
        String n = c.getSimpleName();
        if (n.endsWith("ListView")) {
            return Kind.LIST;
        }
        if (n.endsWith("DetailView")) {
            return Kind.DETAIL;
        }
        if (n.endsWith("FormView") || n.endsWith("NewView")) {
            return Kind.FORM;
        }
        return null;
    }

    private static List<String> check(JavaClass c, Kind kind) {
        List<String> found = new ArrayList<>();
        if (!c.isAssignableTo(kind.base)) {
            found.add("is named like a " + kind + " screen but does not extend " + simple(kind.base)
                    + ": do not hand-build screens");
            return found;
        }
        if (!c.getModifiers().contains(JavaModifier.FINAL)) {
            found.add("must be final");
        }
        if (!c.isAnnotatedWith("com.vaadin.flow.router.Route")) {
            found.add("must carry @Route");
        }
        long hooks = c.getMethods().stream().filter(m -> isDefinition(m, kind)).count();
        if (hooks == 0) {
            found.add("must override `protected " + kind.definitionReturn + "<..> define()`");
        } else if (hooks > 1) {
            found.add("must override exactly one of define() and defineShared()");
        }
        Set<String> called = c.getMethodCallsFromSelf().stream().map(call -> call.getTarget().getName())
                .collect(Collectors.toSet());
        for (String name : kind.required) {
            if (!called.contains(name)) {
                found.add("definition must call ." + name + "(...)");
            }
        }
        if (kind == Kind.LIST && !called.contains("filter") && !called.contains("chips")) {
            found.add("definition must declare filters with .filter(...) or .chips(...)");
        }
        if (kind == Kind.FORM && !called.contains("list") && !called.contains("returnToList")) {
            found.add("definition must declare its return target with .list(...) or .returnToList(...)");
        }
        boolean usesList = c.getMethodCallsFromSelf().stream()
                .anyMatch(call -> call.getTarget().getName().equals("define")
                        && call.getTargetOwner().getSimpleName().endsWith("ListView"));
        if (kind == Kind.DETAIL) {
            long panels = c.getMethodCallsFromSelf().stream()
                    .filter(call -> call.getTarget().getName().equals("panel")).count();
            if (panels < 2) {
                found.add("detail needs at least two .panel(...) calls, has " + panels);
            }
            if (!usesList) {
                found.add("detail must derive from its list (master layout): "
                        + "Components.entityDetail(new <Entity>ListView(service).define())");
            }
        }
        Collection<String> raw = c.getDirectDependenciesFromSelf().stream().map(d -> d.getTargetClass().getName())
                .filter(RAW_LAYOUTS::contains).collect(Collectors.toCollection(TreeSet::new));
        if (!raw.isEmpty()) {
            found.add("must not use raw layouts " + raw);
        }
        if (c.getDirectDependenciesFromSelf().stream()
                .anyMatch(d -> d.getTargetClass().getName().equals("com.holonplatform.core.datastore.Datastore"))) {
            found.add("must not touch Datastore; go through the service");
        }
        return found;
    }

    private static boolean isDefinition(JavaMethod m, Kind kind) {
        return switch (kind) {
            case FORM -> !m.getModifiers().contains(JavaModifier.STATIC)
                    && (m.getName().equals("define") && m.getRawReturnType().getSimpleName().equals("EntityFormBuilder")
                            || m.getName().equals("defineShared")
                                    && m.getRawReturnType().getSimpleName().equals("EntityFormDefinition"));
            default -> m.getName().equals("define") && !m.getModifiers().contains(JavaModifier.STATIC)
                    && m.getRawReturnType().getSimpleName().startsWith(kind.definitionReturn);
        };
    }

    private static String simple(String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }
}
