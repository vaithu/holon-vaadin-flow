# Holon Vaadin Flow Navigator – New Features

New features of the `holon-vaadin-flow-navigator` module, aligned with **Vaadin 25.3**, available since `12.0.1`.

All new `Navigator` API methods are `default` methods, so existing custom `Navigator` implementations keep working.

| # | Feature | Main API |
|---|---------|----------|
| 1 | [Route template parameters](#1-route-template-parameters) | `@RouteParameter` |
| 2 | [Leave guard methods](#2-leave-guard-methods) | `@OnLeave` |
| 3 | [`@DenyAll` / `@AnonymousAllowed` support](#3-denyall--anonymousallowed-support) | security annotations |
| 4 | [Replace history navigation](#4-replace-history-navigation) | `replaceHistory()` |
| 5 | [Configurable link highlight](#5-configurable-link-highlight) | `NavigationLink.Builder` |
| 6 | [New parameter types](#6-new-parameter-types) | `UUID`, `Instant`, `ZonedDateTime` |
| 7 | [Route access check](#7-route-access-check) | `Navigator.isAccessible` |
| 8 | [Secured navigation menu](#8-secured-navigation-menu) | `NavigationMenu` |
| 9 | [Localized page titles](#9-localized-page-titles) | `@LocalizedPageTitle` |
| 10 | [Unsaved changes leave guard](#10-unsaved-changes-leave-guard) | `HasUnsavedChanges`, `@ConfirmLeave` |
| 11 | [Reactive query parameters (signals)](#11-reactive-query-parameters-signals) | `ValueSignal` fields |
| 12 | [Parameters validation](#12-parameters-validation) | Bean Validation |
| 13 | [Record query parameters](#13-record-query-parameters) | `@QueryParameterRecord` |
| 14 | [Breadcrumbs](#14-breadcrumbs) | `NavigationBreadcrumbs` |

---

## 1. Route template parameters

Inject Vaadin route template parameters (`:name`, optional `:name?`, wildcard `:name*`, regex `:id(\d+)`) into view fields, just like `@QueryParameter`.

```java
@Route("orders/:orderId/:tab?")
public class OrderView extends Div {

    @RouteParameter
    private Long orderId;              // required, converted to Long

    @RouteParameter
    private Optional<String> tab;      // optional parameter

    @QueryParameter
    private String filter;             // query parameters work alongside
}

@Route("documents/:path*")
public class DocumentView extends Div {

    @RouteParameter
    private List<String> path;         // one element per path segment
}

@Route("reports/:year?")
public class ReportView extends Div {

    @RouteParameter(defaultValue = "2025")
    private Integer year;
}
```

Navigating with route parameters:

```java
Navigator navigator = Navigator.get();

navigator.navigation(OrderView.class)
        .withRouteParameter("orderId", 42L)
        .withRouteParameter("tab", "lines")
        .withQueryParameter("filter", "open")
        .navigate();

String url = navigator.navigation(DocumentView.class)
        .withRouteParameter("path", Arrays.asList("reports", "2025"))
        .asLocationURL();                                   // documents/reports/2025

navigator.navigateTo(OrderView.class, new RouteParameters("orderId", "42"));

NavigationLink link = NavigationLink.builder(OrderView.class)
        .withRouteParameter("orderId", 42L)
        .text("Order 42")
        .build();
```

> A parameter name not declared in the route template (including parent `@RoutePrefix`) fails fast with a `NavigationTargetConfigurationException`.

---

## 2. Leave guard methods

`@OnLeave` methods run on the Vaadin *before leave* event. They can postpone the navigation.

```java
@Route("some/path")
public class EditView extends Div {

    private boolean dirty;

    @OnLeave
    public void onLeave() {
        // release resources
    }

    @OnLeave
    public void confirmLeave(BeforeLeaveEvent event) {
        if (dirty) {
            ContinueNavigationAction action = event.postpone();
            askUserConfirmation(action::proceed);
        }
    }
}
```

---

## 3. `@DenyAll` / `@AnonymousAllowed` support

In addition to `@Authenticate`, `@RolesAllowed` and `@PermitAll`:

```java
@Authenticate
public class MainLayout extends Div implements RouterLayout { }

@AnonymousAllowed                       // accessible without login, despite the layout
@Route(value = "public", layout = MainLayout.class)
public class PublicView extends Div { }

@DenyAll                                // never accessible
@Route(value = "disabled", layout = MainLayout.class)
public class DisabledView extends Div { }
```

Precedence: `@DenyAll` > `@AnonymousAllowed` > `@RolesAllowed` > `@PermitAll`.

---

## 4. Replace history navigation

Navigate without adding a browser history entry. This is useful for filter and sort changes.

```java
Navigator.get().navigation("orders")
        .withQueryParameter("status", "open")
        .replaceHistory()
        .navigate();

Navigator.get().navigateReplacingHistory("orders",
        Collections.singletonMap("status", "closed"));
```

---

## 5. Configurable link highlight

`NavigationLink` uses the Vaadin `RouterLink` highlight support, which you can customize:

```java
NavigationLink link = NavigationLink.builder("orders")
        .highlightCondition(HighlightConditions.sameLocation())
        .highlightAction(HighlightActions.toggleClassName("active"))
        .text("Orders")
        .build();
```

---

## 6. New parameter types

Query and route parameters now support `UUID`, `Instant` and `ZonedDateTime`, as well as the existing types.

```java
@Route("some/path")
public class TypesView extends Div {

    @QueryParameter private UUID id;
    @QueryParameter private Instant since;          // ISO-8601, e.g. 2025-01-02T10:00:00Z
    @QueryParameter private ZonedDateTime at;
}
```

---

## 7. Route access check

Check access without navigating. You can also auto-hide links the user can't open.

```java
boolean canOpen     = Navigator.get().isAccessible(OrdersView.class);
boolean canOpenPath = Navigator.get().isAccessible("orders/123");   // unknown paths -> false

NavigationLink link = NavigationLink.builder(OrdersView.class)
        .text("Orders")
        .hideWhenNotAccessible()          // re-evaluated on AuthContext changes
        .build();
```

---

## 8. Secured navigation menu

This builds on Vaadin `@Menu`. It filters out routes the current user can't access, and routes that need route parameters.

```java
@Route("customers")
@PageTitle("Customers")
@Menu(order = 1, icon = "vaadin:users")
public class CustomersView extends Div { }

// Ready-made SideNav, refreshed when the authentication changes
SideNav nav = NavigationMenu.sideNav()
        .label("Main menu")
        .filter(entry -> !entry.path().startsWith("/admin"))
        .itemConfigurator((item, entry) -> item.addClassName("menu-item"))
        .build();

// Or just the entries, to build a custom menu
List<MenuEntry> entries = NavigationMenu.getMenuEntries();
```

---

## 9. Localized page titles

```java
@Route("invoices")
@PageTitle("Invoices")
@LocalizedPageTitle(value = "Invoices", messageCode = "title.invoices")
public class InvoicesView extends Div { }
```

To localize titles across the whole app, including menu and breadcrumbs, register the generator. For example, as a Spring bean:

```java
@Bean
public PageTitleGenerator pageTitleGenerator() {
    return new LocalizedPageTitleGenerator();   // also treats @PageTitle values as message codes
}
```

Or for a single route, use `@DynamicPageTitle(LocalizedPageTitleGenerator.class)`.

---

## 10. Unsaved changes leave guard

A declarative "discard changes?" confirmation. You don't need to write any `@OnLeave` code.

```java
// Option A: the view itself reports its state
@Route("edit")
public class EditView extends Div implements HasUnsavedChanges {

    private boolean modified;

    @Override
    public boolean hasUnsavedChanges() {
        return modified;
    }
}

// Option B: mark Binder / HasFormView / HasUnsavedChanges fields
@Route("customer")
@ConfirmLeave(value = "Discard the customer changes?", messageCode = "customer.discard")
public class CustomerView extends Div {

    @ConfirmLeave
    private final Binder<Customer> binder = new Binder<>(Customer.class);   // uses binder.hasChanges()
}
```

If there are unsaved changes, navigation is postponed and a confirmation dialog opens. The guard runs after `@OnLeave` methods. It covers in-app navigation only, not closing or reloading the browser tab.

---

## 11. Reactive query parameters (signals)

Declare a query parameter as a Vaadin `ValueSignal`. Navigation sets its value, and changing the signal updates the URL through `history.replaceState`. This keeps view state bookmarkable.

```java
@Route("products")
public class ProductsView extends Div {

    @QueryParameter(defaultValue = "1")
    private final ValueSignal<Integer> page = new ValueSignal<>(1);

    @QueryParameter("q")
    private final ValueSignal<String> search = new ValueSignal<>(null);

    public ProductsView() {
        Signal.effect(this, () -> reload(search.get(), page.get()));
    }

    public void nextPage() {
        page.set(page.peek() + 1);       // URL becomes ...?page=2
    }
}
```

A `null` value, or a value equal to the default, removes the parameter from the URL. Signals work for query parameters only.

---

## 12. Parameters validation

If a Bean Validation implementation (for example Hibernate Validator) is on the classpath, constraints on `@QueryParameter`, `@RouteParameter` and `@QueryParameterRecord` fields are validated. This happens after injection and before `@OnShow`.

```java
@Route("search")
public class SearchView extends Div {

    @QueryParameter
    @NotBlank
    private String q;

    @QueryParameter(defaultValue = "1")
    @Min(1)
    private int page;

    @QueryParameterRecord(prefix = "filter.")
    @Valid                               // also validates the record components
    private OrderFilter filter;
}
```

Violations throw an `InvalidNavigationParameterException`, with messages like `page: must be greater than or equal to 1`.

```xml
<!-- jakarta.validation-api is optional for the navigator: add a provider to enable it -->
<dependency>
    <groupId>org.hibernate.validator</groupId>
    <artifactId>hibernate-validator</artifactId>
</dependency>
```

---

## 13. Record query parameters

Group related query parameters into a Java `record`.

```java
public record OrderFilter(
        String customer,                                          // ?customer=...
        @QueryParameter(value = "p", defaultValue = "1") int page,// ?p=...
        List<String> tags,                                        // ?tags=a&tags=b
        Optional<LocalDate> from) { }

@Route("orders")
public class OrderListView extends Div {

    @QueryParameterRecord
    private OrderFilter filter;

    @QueryParameterRecord(prefix = "other.")    // ?other.customer=...&other.p=...
    private OrderFilter other;
}
```

Build URLs from a record instance:

```java
Navigator.get().navigation("orders")
        .withQueryParameters(new OrderFilter("acme", 2, List.of("new"), Optional.empty()))
        .navigate();                     // orders?customer=acme&p=2&tags=new
```

---

## 14. Breadcrumbs

A Vaadin `Breadcrumbs` component that rebuilds itself from the route hierarchy on every navigation. It respects access rules and uses localized titles.

```java
Breadcrumbs breadcrumbs = NavigationBreadcrumbs.builder()
        .home("Home", HomeView.class)       // prepended if not already in the hierarchy
        .hideNotAccessible(true)            // otherwise rendered as plain text
        .includeCurrent(true)               // current view as the last item
        .itemConfigurator((item, route) -> item.addClassName("crumb"))
        .build();

// or with defaults
Breadcrumbs simple = NavigationBreadcrumbs.create();
```

---

## Further reading

- Reference docs: `documentation/src/docs/asciidoc/reference/_navigator.adoc`
- Compiled examples: `ExampleNavigation19`, `ExampleNavigation20` and `ExampleNavigation21` in `documentation/src/main/java/com/holonplatform/vaadin/flow/examples/`
- Tests: `TestRouteParameters`, `TestNavigatorFeatures` and `TestNavigatorExtensions` in `navigator/src/test/java/...`
