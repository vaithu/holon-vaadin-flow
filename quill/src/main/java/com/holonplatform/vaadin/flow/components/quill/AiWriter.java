package com.holonplatform.vaadin.flow.components.quill;

/**
 * Provider-neutral writing assistant used by {@link QuillAiPanel}. Implement it on top of any LLM (Ollama, OpenAI,
 * Anthropic, Spring AI, ...). It is called off the UI thread, so blocking calls are fine.
 */
@FunctionalInterface
public interface AiWriter {

	/** What the assistant should do with the user's text. */
	enum Mode {
		/** Write a complete text from the instruction (the gist of what to say). */
		DRAFT("Write from my notes"),
		/** Rewrite the current text so it reads clearly and professionally. */
		POLISH("Polish the text"),
		/** Make the current text shorter, keeping every key fact. */
		SHORTEN("Make it shorter"),
		/** Rewrite the current text in a formal tone. */
		FORMAL("More formal"),
		/** Rewrite the current text in a warm, friendly tone. */
		FRIENDLY("More friendly");

		private final String label;

		Mode(String label) {
			this.label = label;
		}

		public String getLabel() {
			return label;
		}
	}

	/**
	 * @param instruction what the user wants to say or change, may be empty for non-{@link Mode#DRAFT} modes
	 * @param currentHtml the HTML currently in the editor (may be empty), e.g. the draft or a quoted message
	 * @param mode the requested operation
	 * @return the generated text as simple HTML. The panel sanitises it before display
	 * @throws Exception when the model cannot be reached or fails
	 */
	String write(String instruction, String currentHtml, Mode mode) throws Exception;

}
