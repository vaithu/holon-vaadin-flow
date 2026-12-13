# Sheet

A mobile-first slide-in panel inspired by shadcn/ui {@code Sheet}.

With the framework's mobile presentation, the close control stays beside the title and description,
including on narrow phones. The panel is one scrollable surface: its header, content and footer scroll
together rather than pinning actions or the title. Desktop sheets retain their independent body scroller.

## Class

- **Package:** `com.iyensoft.vaadin.flow.components`
- **Source:** `core/src/main/java/com/iyensoft/vaadin/flow/components/Sheet.java`
- **Signature:** `public class Sheet extends Div`

## Key APIs

### Factory methods

- `SheetBuilder builder()`
- `SheetBuilder builder(Side side)`

### Common methods

- `String getCssClass()`
- `void open()`
- `void close()`
- `boolean isOpen()`
- `void detach()`
- `void closeFromHistory()`
- `Side getSide()`
- `void setSide(Side side)`
- `SheetTitle getSheetTitle()`
- `void setTitle(SheetTitle title)`
- `void setTitle(String text)`
- `void setTitle(Localizable localizable)`

## Usage

```java
Sheet component; // See source for constructor/builder options
```
