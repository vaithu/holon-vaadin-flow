# holon-vaadin-flow-quill

Rich text editor for Vaadin Flow, wrapping [Quill 2.0.3](https://quilljs.com) (BSD-3-Clause).

- `QuillEditor`: a `HasValue<String>` field whose value is HTML
- Quill is vendored in `META-INF/resources/quill` (with its license), so no CDN is needed
- Toolbar presets: `FULL`, `BASIC`, `MINIMAL`; `setReadOnly`, `setPlaceholder`

```java
QuillEditor editor = new QuillEditor();
editor.setToolbar(QuillEditor.Toolbar.BASIC);
editor.setHeight("300px");
editor.addValueChangeListener(e -> save(sanitize(e.getValue())));
```

The HTML value comes from the browser: sanitize it before storing or rendering it elsewhere.

## AI writing assistant

`QuillAiPanel` adds a Help me write panel to a `QuillEditor`. It is provider neutral: implement the `AiWriter` interface on any LLM (the demo ships `OllamaAiWriter` for a local Ollama server). The suggestion is sanitised, previewed, and only inserted after the user confirms.

