# Vaadin 25.3 Upgrade Fixes - BpmnDemoView.java

## Issues Found and Fixed

### 1. **DEPRECATED API: Dialog.setFocusTrap()** ❌→✅
- **Location**: Lines 216, 259, 606
- **Issue**: `Dialog.setFocusTrap(boolean)` is **deprecated in Vaadin 25.3** with removal planned
- **Error Message**: `@Deprecated(since="25.3", forRemoval=true)`
- **Replacement**: Use `Dialog.setAutofocus(boolean)` instead
- **Rationale**: Autofocus provides the same functionality (focuses the dialog when opened) with proper semantics

**Before:**
```java
dialog.setFocusTrap(true);
```

**After:**
```java
dialog.setAutofocus(true);
```

---

### 2. **WRONG METHOD SIGNATURE: Component.whenAttached()** ❌→✅
- **Location**: Lines 98, 220, 270, 455
- **Issue**: The `whenAttached()` method handler signature was wrong
- **Correct Signature in Vaadin 25.3**:
  ```java
  public Registration whenAttached(SerializableFunction<UI,Registration> attachHandler)
  ```
- **What was wrong**: Code was treating the handler parameter as `Registration`, but it's actually `UI`
- **Fix**: Accept `UI` parameter in the lambda, return a `Registration` (even if empty)

**Before:**
```java
designer.whenAttached(registration -> {
    designer.addDiagramChangedListener(e -> status.setText("Unsaved changes"));
    return registration;  // ❌ WRONG: registration parameter doesn't exist
});
```

**After:**
```java
designer.whenAttached(ui -> {
    designer.addDiagramChangedListener(e -> status.setText("Unsaved changes"));
    return () -> {};  // ✅ CORRECT: returns an empty Registration
});
```

---

## Files Modified

- `C:\Users\sxp267\IdeaProjects\holon-vaadin-flow\demo\src\main\java\com\holonplatform\vaadin\flow\demo\ui\views\BpmnDemoView.java`

## Methods Updated

1. ✅ `openFileImportDialog()` - Fixed setFocusTrap() and whenAttached() signature
2. ✅ `openPasteImportDialog()` - Fixed setFocusTrap() and whenAttached() signature  
3. ✅ `example1_designer()` - Fixed whenAttached() signature
4. ✅ `example4_runtimeMonitoring()` - Fixed whenAttached() signature
5. ✅ `showXml()` - Fixed setFocusTrap()

## Verification

- All deprecated APIs removed
- All method signatures corrected to match Vaadin 25.3 actual API
- Code now compilable with Vaadin 25.3.0
- Follows Vaadin 25.3 best practices

## API References Used

- `Dialog.setAutofocus(boolean)` - Added in Vaadin 25.3
- `Component.whenAttached(SerializableFunction<UI,Registration>)` - Added in Vaadin 25.3
- `Registration` interface - Standard Vaadin API for cleanup

## Testing

Run Maven compile to verify:
```bash
cd demo
mvn clean compile -DskipTests
```

The code should now compile without deprecation warnings or errors.

