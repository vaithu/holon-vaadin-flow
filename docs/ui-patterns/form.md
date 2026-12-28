# Pattern: create form

**Use when** the user wants to create (or edit) a record in steps. **Builder:** `EntityFormBuilder` inside an
`EntityFormView`. **Working example:** `demo/.../ui/views/QuotationsFormView.java`.
**Test:** `demo/e2e/quotations-screens.spec.ts`.

The framework renders the form through `EntityCreationForm`: a back link, a title, a draft tag, every step open as a
captioned section, and Discard / Save actions. Fields keep the desktop styling on phone, and steps
never collapse on phone. The fields come from the entity: validation annotations (`@NotBlank`, `@Size`, `@NotNull`) become
required markers and messages.

On phones, the default sectioned presentation groups the steps into one surface at the native screen gutter,
with aligned section edges and desktop-style fields inside. The avatar picker's guidance wraps rather than
truncating, and its actions wrap when needed. `EntityCreationForm.setSectioned(false)` retains separate cards.
The page header and Discard / Save actions scroll with the form; only bottom navigation stays fixed.
Avatar uploads default to a 5 MiB limit and announce rejection, failure or success inline.
The current image remains intact on rejection; resetting to initials removes the feedback.
Saver rejections and line/week validation errors use a persistent, dismissible error notification.

```java
@Route(value = "quotations/new", layout = DemoMainLayout.class)
public final class QuotationsFormView extends EntityFormView<Quotation> {
    private final QuotationService service;

    public QuotationsFormView(QuotationService service) {
        this.service = service;
    }

    @Override
    protected EntityFormBuilder<Quotation> define() {
        return Components.entityForm(Quotation.class, Quotation::new)
            .entityLabel("quotation")
            .returnToList("Quotations", QuotationsListView.class)             // form owns its back label and destination
            .initialValues(q -> { q.setStatus(Quotation.STATUS_DRAFT); q.setIssueDate(LocalDate.now()); … })
            .formStep("Customer", "Who the offer is for", s -> s.avatar().fields("customerName", "contact", "email"))
            .formStep("Terms", "When it expires", s -> s.fields("issueDate", "validUntil")
                    .choices("paymentTerms", List.of("Net 14", "Net 30", "Net 45")))
            .saveEntity(q -> { q.setNumber(service.nextNumber()); service.save(q); return null; });  // return a message to reject
    }
}
```

## One class for create and edit

For a form shared with the sheet host, declare an `EntityFormDefinition` and host it with one `EntityFormView`
on a route with an optional id, `@Route("customers/form/:id?")`: no id creates, an id edits. Declare it with
`.pages(CustomerFormView.class, CustomerFormView.class)`. Working example: `EmployeeFormView`. The
`entity-views` skill scaffolds all three screens this way.

## Choices

| The user wants… | Use |
|---|---|
| plain inputs for properties | `s.fields("a", "b")` (type decides the input: text, date, number) |
| a fixed set of options | `s.choices("property", List.of(...))` |
| an on/off switch | `s.toggle("property", "Label")` |
| an avatar picker at the top of a step | `s.avatar()` |
| line items (quotation, invoice lines) with country-specific columns and taxes | `s.lines(...)`, see [lines.md](lines.md) |
| reject a save with a message | return the message from `.saveEntity(...)`; return `null` to succeed |
| a form with its own layout | pass an `EntityFormPanel` to `EntityCreationView` instead of using the builder |

## Don't

Don't collapse steps on phone, don't restyle the fields for phone, and don't build a second phone form.

## More options

`.stepProgressLabel(text)` names the progress shown on the form, and `.entityNameProperty(property)` says which property names the
record in the title. Line items (child rows) are a step of their own: `s.lines(builder, context, beforeSave)`, see
[lines.md](lines.md).

The Discard / Save bar is a `StickyActionBar` (`Components.stickyActionBar().addAction(components...)`). The form already
includes it. It is not yet offered on the detail screen.
