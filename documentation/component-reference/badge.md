# Badge

Use Vaadin's native `Badge` component to display compact status, count, or label
information. The component is provided by `com.vaadin:vaadin-badge-flow`, which
is included through this project's `com.vaadin:vaadin-core` dependency.

```java
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;

Badge badge = new Badge("Approved");
badge.addThemeVariants(BadgeVariant.SUCCESS, BadgeVariant.SMALL);
```

Available variants include `SUCCESS`, `WARNING`, `ERROR`, `CONTRAST`, `FILLED`,
and `SMALL`. Variants can be combined.
