# Pattern: detail

Embedded details whose host route requires query parameters can declare
`.backLinkLabel("Roles").backAction(() -> navigateToRoleDirectory())`. The callback must
navigate to a real host route; it replaces the phone back link's default target.

For a dedicated detail route with its directory on another page, add
`.detailOnly()`. The selected detail occupies the desktop page and no master
list is constructed. Phone content and navigation remain the same.

Content tabs mount only the selected content. Leaving a tab discards its component tree; returning
rebuilds it from the current entity. Overview panel/hero suppliers run only while Overview is selected.
On phones, cover artwork is also removed for compact content tabs and recreated on return, not hidden.
Keep persistent business state in the entity/service rather than an inactive tab component.

For a key-value command, use `KeyValueItem.setClickable(true)` and attach its click listener.
The row then exposes button semantics, a tab stop, visible focus and Enter/Space activation.
Turn it off with `setClickable(false)` to remove the keyboard listener and restore informational
list-item semantics. Nested controls retain their own keyboard behaviour.

**Use when** the user wants to open one record and see its facts, related data and actions.
**Builder:** `EntityDetailBuilder` inside an `EntityDetailView`. **Working example:**
`demo/.../ui/views/QuotationDetailView.java`. **Test:** `demo/e2e/quotations-screens.spec.ts`.

On desktop the detail sits beside the list's master pane. On a phone it is its own screen with a back link, a hero,
quick-action tiles, tabs and grouped sections. One declaration makes both.
Changing a master-pane chip, including "All", resets the listing to page one and restores its row count for the new filter.
The detail owns its master-pane label and row summary with `.masterHeading(...)` and `.masterRowContent(...)`; the list
definition supplies the records, filters and search. If `.masterHeading(...)` is omitted, the pane has no heading and
the phone back link uses the generic “Back” label rather than inheriting a label from the list.

```java
@Route(value = "quotations/:id", layout = DemoMainLayout.class)
public final class QuotationDetailView extends EntityDetailView<Quotation> {
    private final QuotationService service;

    public QuotationDetailView(QuotationService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<Quotation> define() {
        return Components.entityDetail(new QuotationsListView(service).define())   // reuses the list for the master pane
            .entityLookup(id -> service.findById(Long.parseLong(id)))
            .initialEntity(service::findFirst)
            .masterHeading("Quotations")                                       // detail owns the master-pane/back label
            .masterRowContent(q -> new MasterRow(q.getCustomerName(),
                    q.getNumber() + " · " + q.validity(), UIUtils.formatMoney(q.getTotal(), q.getCurrency()),
                    amountTone(q), q.getStatus(), STATUS_TONES.get(q.getStatus())))
            .breadcrumbPrefix(new BreadcrumbsItem("CRM", IndexView.class),
                        new BreadcrumbsItem("Quotations", QuotationsListView.class))
            // no backLinkLabel: the detail returns to the route the list declared, labelled with the list title
            .entityHeader(q -> Components.materialHeader()
                    .media(Components.avatar(q.getCustomerName()).build())
                    .headline(q.getCustomerName())
                    .subtitle(new Span(q.getNumber() + " · valid until "
                            + UIUtils.formatDateShort(q.getValidUntil())))
                    .tags(Components.statusBadge(q.getStatus(), StatusBadge.Variant.SUCCESS))
                    .build())
            .heroStrip(q -> Components.heroStrip().variant(HeroStrip.Variant.DARK)
                    .cell(c -> c.header("Total").content(UIUtils.formatMoney(q.getTotal(), q.getCurrency())))
                    .build())
            .detailPanel("Customer", q -> Components.keyValueList().asFields()
                    .addItem("Contact", q.getContact()).addItem("Email", q.getEmail()))
            .detailPanel("Totals", q -> Components.keyValueList().asFields()
                    .addItem("Total", UIUtils.formatMoney(q.getTotal(), q.getCurrency())))
            .detailTab("Line items", q -> lineItems(service, q))                 // your own component per tab (document lines: lines.md)
            .tile(VaadinIcon.PAPERPLANE, "Send", null)                           // phone quick actions
            .entityAction(EntityDetailConfigurator.ActionType.PRIMARY, "Convert to order", VaadinIcon.CART, null); // desktop header button
    }
}
```

## Choices

Use `EntityDetailConfigurator.ActionType` to select a primary, decision or overflow-menu presentation. A plain
`.entityAction(label, icon, handler)` is the standard desktop header button.

| The user wants… | Use |
|---|---|
| label/value facts, grouped | `.detailPanel(title, item -> Components.keyValueList().asFields().addItem(label, value))` |
| a custom entity header | `.entityHeader(item -> Components.materialHeader()...build())`, with `StatusBadge` components in its tags |
| a configurable hero / metric strip | `.heroStrip(item -> Components.heroStrip()...build())` |
| image-first detail | `.coverMedia(item -> imageComponent)`: cover above the phone tabs with overlaid navigation in Overview; content tabs replace it with a compact record header. Desktop shows the same cover in Overview. |
| final primary action / price | `.detailFooter(item -> component)`: ordinary content at the end of the detail on phone and desktop; scrolls with the page. |
| related data (lines, history, files) | `.detailTab(label, item -> component)`. The first tab is the overview; rename it with `.overviewTabLabel(label)` |
| a block of your own content among the sections | `.detailPanel(title, item -> component)` |
| a panel with a trailing header button for the item | `.detailPanel(title, item -> component, (item, header) -> header.actions(button))` |
| free content under the sections | `.detailBody(item -> component)` |
| totals with a bold final row | `.detailPanel("Price details", o -> totals(o))`, where `totals` builds a `TotalsCard` (below) |
| phone quick actions | `.tile(icon, label, handler)` |
| desktop header buttons | `.entityAction(label, icon, handler)` for a standard button; `.entityAction(ActionType.PRIMARY, ...)` for the prominent button. `.iconAction` is available in `DesktopDetailPresentation` |
| an overflow menu (⋯) in the header | `.entityAction(ActionType.MENU, label, icon, [visibleFor,] handler)`; `.entityAction(ActionType.DESTRUCTIVE_MENU, ...)` for an entry that is hard to undo. The phone top bar's "more" menu carries the same entries. After an entry has run, the screen shows the entity as `entityLookup` returns it, so the menu offers what applies now |

Tabs and actions can also be conditional: the overloads taking `visibleFor` are evaluated for the current entity. Capture the user's permission check there when appropriate:

```java
.detailTab("Audit", item -> authContext.isPermitted("quotation:audit"), item -> auditTrail(item))
.entityAction(EntityDetailConfigurator.ActionType.PRIMARY, "Send", VaadinIcon.PAPERPLANE,
        item -> authContext.isPermitted("quotation:send"), service::send)
```

The `visibleFor` overload is available for `.tile`, `.entityAction`, `.iconAction` and every typed `.entityAction` presentation.
Visibility is presentation only; the handler and service must still enforce authorization.

Components for the content of a tab or panel: `Components.keyValueList()` for label/value rows (`addItem(key, value)`),
`Components.timelineStepper()` for history, `TotalsCard` for sums, `Components.avatar(name)` for people.

On phones, ordinary HeroStrip strips with four or more metrics use two columns with container-relative
value sizing so full monetary amounts remain readable; shorter strips keep their compact columns.
`.summary()` instead gives the first metric a full-width headline on phones and keeps its supporting figures compact.
Neither presentation changes desktop layout.

`JewelleryItemView` demonstrates `.coverMedia(...)` and `.detailFooter(...)` without a second mobile component tree.
Each function must return a fresh, non-null component for the selected entity. Existing declarations without
these slots retain the standard header/quick-action structure. Put the final record action in the footer rather
than duplicating it in the header. Phone page headers and action footers scroll with the content; only the
bottom tab navigation stays fixed. The application supplies business labels and handlers, not fixed positioning.
Keep this area concise. Declare its main button with `.primary()`; secondary and semantic button variants keep
their roles. Existing decision actions remain in the scrollable content rather than creating a second fixed bar.
On a phone, changing from Overview to a content tab replaces the cover with the same declared header between
back and menu controls. Returning to Overview restores the image and original header placement. This header
also scrolls; no duplicate identity component or application-specific phone layout is needed.
For compact document entries, use a Card's `headerPrefix(icon)` and `headerSuffix(action)` slots with its title
and subtitle, rather than placing a second action row in its footer.

## Workflow diagram

Use `Components.workflowDiagram()` for an explanatory, read-only workflow map, not an editor or a workflow engine.
Java builds all cards, labels, guidance, and accessible relationship lists through Holon `Components` builders.
The client renderer creates only the SVG connectors and positions the same component tree; Java contains no raw HTML.
Nodes grow to fit their descriptions. SVG arrows connect them; a bottom exit and a dashed semantic
accent distinguish exception branches. Choose `.orientation(Orientation.HORIZONTAL)` (default) or
`.orientation(Orientation.VERTICAL)`. A viewport or available component width below 768px always uses vertical layout,
even when horizontal is requested. Resizing updates the same node tree without a server round-trip.
`Node` and `Link` are immutable nested types of `com.iyensoft.vaadin.flow.components.WorkflowDiagram`.

```java
.detailPanel("Workflow", item -> Components.workflowDiagram()
    .ariaLabel("RFQ workflow")
    .orientation(Orientation.HORIZONTAL)
    .guided(true)
    .width("100%")
    .graph(List.of(
        Node.at("sent", "RFQ sent", "Sent to suppliers", 24, 40).state(State.COMPLETE),
        Node.at("waiting", "Awaiting quotes", "Waiting for replies", 260, 40).state(State.CURRENT),
        Node.at("compare", "Compare quotes", "Price, delivery, terms", 496, 40),
        Node.at("review", "Review missing quotes", "Remind or invite alternatives", 496, 230)
            .state(State.ERROR)),
        List.of(
            Link.between("sent", "waiting").tone(AccentColor.SUCCESS),
            Link.between("waiting", "compare"),
            Link.between("waiting", "review").fromBottom().dashed()
                .tone(AccentColor.ERROR).label("Deadline missed")))
    .build())
```

The read-only canvas uses a subtle dot grid, compact status-marked cards, and pill-shaped branch
labels. It intentionally has no editing toolbar or settings panel.
Positions are horizontal canvas coordinates; cards are 184px wide with a 96px minimum height, so leave room for
connectors, longer text, and labels. Vertical layout uses the declared node order, centers responsive-width cards,
and routes skips and loops along the side rather than through other cards.
Horizontal connectors are straight when cards share a vertical span; other connections use right-angle routes.
Card boundaries use 2px, contrasting brand palette outlines. Theme checks require at least 3:1 contrast against
the card surface and cover live preset/generated-theme switches in light, dark, and mixed modes.
Current steps show a brand-coloured blinking pulse dot; completed steps show a tick in the brand's success colour.
Reduced-motion preferences keep the current-step dot static. State text remains available to assistive technology.
Mark a question with `Node.at(...).decision()` and label its outgoing links (for example "Yes" and "No").
The diamond marker and outcome list explain each choice. Conditional outcomes are descriptive: the service evaluates
business rules and supplies updated states; the diagram does not execute conditions or change the entity.
Guidance is enabled by default: each `CURRENT` node produces a "You are here" block with its description and
"What happens next" outcomes. Use `.guided(false)` to omit that block, or
`Components.configure(diagram).orientation(Orientation.VERTICAL)` to change the desktop preference at runtime.
Supply `Localizable` titles, details, labels, and an accessible name when translations are needed.
`State` describes presentation, not domain status. Derive it from the entity and keep real next-action buttons separate
from the diagram. `Components.configure(diagram).graph(nodes, links)` replaces the graph atomically and rejects
duplicate IDs or missing endpoints. Text stays in HTML text nodes; accessible relationship text describes the links.
Working example: `FlowStepperDemoView`, route `/flow-stepper`.

## Don't

No colour literals, no `FooUi` helper class (put business text such as `validity()` on the entity), no in-place swap for
back navigation.

## Not yet

Thumbnails on line rows, an optional
stacked-cards layout with a customer card.

## Totals card

`TotalsCard` has no `Components` factory. Create it and add rows; the variant sets the emphasis:

```java
TotalsCard t = new TotalsCard();
t.addRow("Subtotal", UIUtils.formatMoney(o.getSubtotal(), c));
t.addRow("Discount", "−" + UIUtils.formatMoney(o.getDiscount(), c), TotalsRow.Variant.DISCOUNT);   // success colour
t.addRow("Tax", UIUtils.formatMoney(o.getTax(), c), TotalsRow.Variant.TAX);
t.addRow("Total", UIUtils.formatMoney(o.getTotal(), c), TotalsRow.Variant.GRAND_TOTAL);
```
Use it as `.detailPanel("Price details", o -> totals(o))`. There is no dedicated delivery variant; use `DEFAULT`.

## Phone notes

`.heroStrip`, `.detailPanel`, `.detailBody`, `.detailTab` and `.tile` all appear on the phone detail (a panel is a grouped card on iOS and a
flat block under an accent heading on Android). Standard and primary `.entityAction` buttons and `.iconAction` are desktop only.
Use `.detailTab(label, item -> component)` for tabs with entity-specific content; declared tabs appear on both desktop and phone.

## Accept / Reject

Use `.entityAction(ActionType.DECISION, label, icon, tone, handler)`, at most two: `.entityAction(ActionType.DECISION, "Reject", VaadinIcon.CLOSE, AccentColor.ERROR, o -> service.reject(o))` and `.entityAction(ActionType.DECISION, "Accept", VaadinIcon.CHECK, AccentColor.SUCCESS, o -> service.accept(o))`. On a phone they are equal-width coloured buttons at the end of the scrollable content; on desktop they are coloured buttons in the header. Do not also add them as `.tile` or `.entityAction(ActionType.PRIMARY, ...)`.

## Your own blocks anywhere: `.detailLayout(...)`

To put your own components (a bar, a chart, a banner) between, before or after the sections, compose the overview (the first
tab) as a sequence. The header, the phone tiles and the tab bar stay where they are.

```java
.detailLayout(l -> l
        .hero()                                    // the declared HeroStrip
        .panel("Customer")                       // one declared panel, by its title
        .add(order -> lineShare(service, order))   // yours: built for the item on display, rebuilt when it changes
        .panel("Price details")
        .add(order -> lineChart(service, order))
        .panels())                               // every panel not placed yet (here: Notes)
```
Rules:
- `panel(title)` places one declared panel by its title; an unknown title fails when the screen is
built. `panels()` places everything not placed yet, in the order declared. `content()` places the `.detailBody(...)` block.
- A part you leave out is not shown. Without `.detailLayout(...)` the default order applies (hero, panels as declared, content).
- `add(item -> component)` works on every screen size and gets the phone gutter. **Every block must render on every screen
  size: never hide it, return an empty component, or branch on the view mode.** Fix a component that does not fit a phone in the
  framework.
- `hero()` places the supplied HeroStrip on desktop and phone.

Working example: `SalesOrderDetailView` (`lineShare` and `lineChart`).
