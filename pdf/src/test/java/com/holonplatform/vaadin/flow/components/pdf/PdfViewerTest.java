/*
 * Copyright 2016-2017 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.holonplatform.vaadin.flow.components.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.JavaScript;
import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.streams.UploadHandler;

/**
 * Browserless tests for the server-side {@link PdfViewer} API: element wiring, property mapping and i18n
 * serialization.
 */
class PdfViewerTest {

	/**
	 * Registering a {@link com.vaadin.flow.server.streams.DownloadHandler} needs an active UI and a locked
	 * session, so the source-related tests run inside this minimal stand-in.
	 * <p>
	 * The service, session and UI are held in fields on purpose: {@code CurrentInstance} keeps only
	 * {@link java.lang.ref.WeakReference}s, so locals would be collectable as soon as this method returns and
	 * a GC before the test body would make {@code UI.getCurrent()} return {@code null}.
	 */
	private VaadinService service;
	private VaadinSession session;
	private UI ui;

	@BeforeEach
	void setUpUiContext() {
		service = mock(VaadinService.class);
		DeploymentConfiguration configuration = mock(DeploymentConfiguration.class);
		when(service.getDeploymentConfiguration()).thenReturn(configuration);
		VaadinService.setCurrent(service);

		session = new AlwaysLockedVaadinSession(service);
		VaadinSession.setCurrent(session);

		ui = new MockUI(session);
		UI.setCurrent(ui);
	}

	@AfterEach
	void tearDownUiContext() {
		UI.setCurrent(null);
		VaadinSession.setCurrent(null);
		VaadinService.setCurrent(null);
		ui = null;
		session = null;
		service = null;
	}

	private static class MockUI extends UI {

		MockUI(VaadinSession session) {
			getInternals().setSession(session);
		}

		@Override
		protected void init(VaadinRequest request) {
			// no-op
		}
	}

	private static class AlwaysLockedVaadinSession extends VaadinSession {

		private final ReentrantLock lock = new ReentrantLock();

		AlwaysLockedVaadinSession(VaadinService service) {
			super(service);
			lock.lock();
		}

		@Override
		public Lock getLockInstance() {
			return lock;
		}

		@Override
		public boolean hasLock() {
			return true;
		}

		@Override
		public void checkHasLock() {
			// always locked
		}
	}

	@Test
	void componentIsMappedToTheCustomElementAndStaticScript() {
		Tag tag = PdfViewer.class.getAnnotation(Tag.class);
		assertEquals("holon-pdf-viewer", tag.value());

		JavaScript script = PdfViewer.class.getAnnotation(JavaScript.class);
		assertEquals("context://pdf/holon-pdf-viewer.js", script.value());
	}

	@Test
	void newViewerHasNoSourceAndIsFocusable() {
		PdfViewer viewer = new PdfViewer();
		assertNull(viewer.getElement().getProperty("src"));
		assertFalse(viewer.getElement().hasAttribute("src"));
		assertEquals("0", viewer.getElement().getAttribute("tabindex"));
		assertEquals("document.pdf", viewer.getFileName());
		assertEquals(1, viewer.getPage());
		assertEquals(0, viewer.getPageCount());
	}

	@Test
	void urlSourceIsSetAsProperty() {
		PdfViewer viewer = new PdfViewer("/files/report.pdf");
		assertEquals("/files/report.pdf", viewer.getElement().getProperty("src"));
		assertFalse(viewer.getElement().hasAttribute("src"));
	}

	@Test
	void byteSourceRegistersAHandlerAttributeAndFileName() {
		PdfViewer viewer = new PdfViewer();
		viewer.setSrc("%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1), "report.pdf");

		// The handler is registered as an attribute so Flow can generate the stream URL.
		assertTrue(viewer.getElement().hasAttribute("src"));
		assertNull(viewer.getElement().getProperty("src"));
		assertEquals("report.pdf", viewer.getFileName());
		assertEquals("report.pdf", viewer.getElement().getProperty("fileName"));
	}

	@Test
	void switchingSourceKindClearsThePreviousOne() {
		PdfViewer viewer = new PdfViewer();
		viewer.setSrc(new byte[] { 1, 2, 3 }, "a.pdf");
		assertTrue(viewer.getElement().hasAttribute("src"));

		viewer.setSrc("/files/b.pdf");
		assertFalse(viewer.getElement().hasAttribute("src"));
		assertEquals("/files/b.pdf", viewer.getElement().getProperty("src"));

		viewer.clear();
		assertNull(viewer.getElement().getProperty("src"));
		assertFalse(viewer.getElement().hasAttribute("src"));
	}

	@Test
	void byteSourceIsDefensivelyCopied() {
		byte[] bytes = new byte[] { 1, 2, 3 };
		PdfViewer viewer = new PdfViewer();
		viewer.setSrc(bytes, "a.pdf");
		bytes[0] = 9;
		// Nothing to assert on the wire; the contract is simply that mutation does not throw
		// and the component keeps its own copy.
		assertTrue(viewer.getElement().hasAttribute("src"));
	}

	@Test
	void noPdfJsBaseUrlIsSentWhenTheBundledAssetsAreUsed() {
		PdfViewer viewer = new PdfViewer();
		assertNull(viewer.getPdfJsBaseUrl());
		// No property means the client falls back to the self-hosted copy bundled in the jar.
		assertNull(viewer.getElement().getProperty("pdfJsBaseUrl"));
	}

	@Test
	void theCdnCanBeSelectedExplicitly() {
		PdfViewer viewer = new PdfViewer();
		viewer.setPdfJsBaseUrl("cdn");
		assertEquals("cdn", viewer.getElement().getProperty("pdfJsBaseUrl"));
	}

	@Test
	void pdfJsBaseUrlCanBeOverriddenPerComponent() {
		PdfViewer viewer = new PdfViewer();
		viewer.setPdfJsBaseUrl("  pdfjs/  ");
		assertEquals("pdfjs/", viewer.getPdfJsBaseUrl());
		assertEquals("pdfjs/", viewer.getElement().getProperty("pdfJsBaseUrl"));

		viewer.setPdfJsBaseUrl(null);
		assertNull(viewer.getPdfJsBaseUrl());
		assertNull(viewer.getElement().getProperty("pdfJsBaseUrl"));
	}

	@Test
	void theDeploymentDefaultPdfJsBaseUrlIsAppliedToNewViewers() {
		String previous = PdfViewer.getDefaultPdfJsBaseUrl();
		try {
			PdfViewer.setDefaultPdfJsBaseUrl("/assets/pdfjs");
			PdfViewer viewer = new PdfViewer();
			assertEquals("/assets/pdfjs", viewer.getPdfJsBaseUrl());
			assertEquals("/assets/pdfjs", viewer.getElement().getProperty("pdfJsBaseUrl"));

			// A per-component value wins, and clearing it falls back to the default rather than the bundled copy.
			viewer.setPdfJsBaseUrl("other/pdfjs");
			assertEquals("other/pdfjs", viewer.getElement().getProperty("pdfJsBaseUrl"));
			viewer.setPdfJsBaseUrl(null);
			assertEquals("/assets/pdfjs", viewer.getElement().getProperty("pdfJsBaseUrl"));
		} finally {
			PdfViewer.setDefaultPdfJsBaseUrl(previous);
		}
	}

	@Test
	void builderConfiguresThePdfJsBaseUrl() {
		PdfViewer viewer = PdfViewer.builder().pdfJsBaseUrl("pdfjs").build();
		assertEquals("pdfjs", viewer.getElement().getProperty("pdfJsBaseUrl"));
	}

	@Test
	void nullSourcesAreRejected() {
		PdfViewer viewer = new PdfViewer();
		assertThrows(IllegalArgumentException.class, () -> viewer.setSrc((com.vaadin.flow.server.streams.DownloadHandler) null));
		assertThrows(IllegalArgumentException.class, () -> viewer.setSrc((byte[]) null, "a.pdf"));
		assertThrows(IllegalArgumentException.class, () -> viewer.setSrc((java.io.File) null));
	}

	@Test
	void zoomModesAndFactorsAreMappedToTheClientProperty() {
		PdfViewer viewer = new PdfViewer();

		viewer.setZoom(PdfZoom.PAGE_WIDTH);
		assertEquals("page-width", viewer.getElement().getProperty("zoom"));

		viewer.setZoom(PdfZoom.PAGE_FIT);
		assertEquals("page-fit", viewer.getElement().getProperty("zoom"));

		viewer.setZoom(PdfZoom.ACTUAL_SIZE);
		assertEquals("page-actual", viewer.getElement().getProperty("zoom"));

		viewer.setZoom(1.5d);
		assertEquals(1.5d, viewer.getElement().getProperty("zoom", 0d), 0.0001d);
	}

	@Test
	void toolbarFlagsAreMappedToClientProperties() {
		PdfViewer viewer = new PdfViewer();
		viewer.setToolbarVisible(false);
		viewer.setSidebarEnabled(false);
		viewer.setSidebarOpen(true);
		viewer.setZoomEnabled(false);
		viewer.setRotateEnabled(false);
		viewer.setSearchEnabled(false);
		viewer.setPrintEnabled(false);
		viewer.setDownloadEnabled(false);
		viewer.setFullscreenEnabled(false);

		assertFalse(viewer.getElement().getProperty("toolbarVisible", true));
		assertFalse(viewer.getElement().getProperty("sidebarEnabled", true));
		assertTrue(viewer.getElement().getProperty("sidebarOpen", false));
		assertFalse(viewer.getElement().getProperty("zoomEnabled", true));
		assertFalse(viewer.getElement().getProperty("rotateEnabled", true));
		assertFalse(viewer.getElement().getProperty("searchEnabled", true));
		assertFalse(viewer.getElement().getProperty("printEnabled", true));
		assertFalse(viewer.getElement().getProperty("downloadEnabled", true));
		assertFalse(viewer.getElement().getProperty("fullscreenEnabled", true));
	}

	@Test
	void setPageUpdatesTheServerSideMirror() {
		PdfViewer viewer = new PdfViewer();
		viewer.setPage(4);
		assertEquals(4, viewer.getPage());
		viewer.setPage(-2);
		assertEquals(1, viewer.getPage());
	}

	@Test
	void builderAppliesEveryConfiguredOption() {
		PdfViewer viewer = PdfViewer.builder()
				.src("/files/report.pdf")
				.fileName("report.pdf")
				.zoom(PdfZoom.PAGE_FIT)
				.rotation(90)
				.sidebarOpen(true)
				.printEnabled(false)
				.fullSize()
				.styleNames("my-viewer")
				.build();

		assertEquals("/files/report.pdf", viewer.getElement().getProperty("src"));
		assertEquals("report.pdf", viewer.getFileName());
		assertEquals("page-fit", viewer.getElement().getProperty("zoom"));
		assertEquals(90, viewer.getElement().getProperty("rotation", 0));
		assertTrue(viewer.getElement().getProperty("sidebarOpen", false));
		assertFalse(viewer.getElement().getProperty("printEnabled", true));
		assertEquals("100%", viewer.getWidth());
		assertEquals("100%", viewer.getHeight());
		assertTrue(viewer.hasClassName("my-viewer"));
	}

	@Test
	void searchRequiresANonNullQuery() {
		PdfViewer viewer = new PdfViewer();
		assertThrows(IllegalArgumentException.class, () -> viewer.search(null));
	}

	@Test
	void annotationSupportIsDisabledByDefaultAndCanBeEnabled() {
		PdfViewer viewer = new PdfViewer();
		assertFalse(viewer.getElement().getProperty("annotationsEnabled", false));

		viewer.setAnnotationsEnabled(true);
		assertTrue(viewer.getElement().getProperty("annotationsEnabled", false));
	}

	@Test
	void saveHandlerRegistersATargetAttributeAndEnablesSaving() {
		PdfViewer viewer = new PdfViewer();
		assertFalse(viewer.getElement().hasAttribute("save-target"));
		assertFalse(viewer.getElement().getProperty("saveEnabled", false));

		viewer.setSaveHandler(UploadHandler.inMemory((metadata, bytes) -> {
			/* no-op */ }));
		assertTrue(viewer.getElement().hasAttribute("save-target"));
		assertTrue(viewer.getElement().getProperty("saveEnabled", false));

		viewer.setSaveHandler(null);
		assertFalse(viewer.getElement().hasAttribute("save-target"));
		assertFalse(viewer.getElement().getProperty("saveEnabled", true));
	}

	@Test
	void stampPresetsAreSerializedAsAJsonArray() {
		PdfViewer viewer = new PdfViewer();
		viewer.setStampPresets(PdfStamp.PAID, PdfStamp.REJECTED);
		assertEquals("[\"paid\",\"rejected\"]", viewer.getElement().getProperty("stampPresets"));

		viewer.setStampPresets(List.of("Needs \"review\""));
		assertEquals("[\"Needs \\\"review\\\"\"]", viewer.getElement().getProperty("stampPresets"));

		viewer.setStampPresets(List.of());
		assertEquals("[]", viewer.getElement().getProperty("stampPresets"));
	}

	@Test
	void annotationApiRejectsNullArguments() {
		PdfViewer viewer = new PdfViewer();
		assertThrows(IllegalArgumentException.class, () -> viewer.setAnnotationTool(null));
		assertThrows(IllegalArgumentException.class, () -> viewer.addStamp((PdfStamp) null));
		assertThrows(IllegalArgumentException.class, () -> viewer.addStamp((String) null));
		assertThrows(IllegalArgumentException.class, () -> viewer.setStampPresets((List<String>) null));
	}

	@Test
	void everyAnnotationToolAndStampHasADistinctClientValue() {
		assertEquals(PdfAnnotationTool.values().length,
				Arrays.stream(PdfAnnotationTool.values()).map(PdfAnnotationTool::getClientValue).distinct().count());
		assertEquals(PdfStamp.values().length,
				Arrays.stream(PdfStamp.values()).map(PdfStamp::getClientValue).distinct().count());
	}

	@Test
	void builderAppliesTheAnnotationOptions() {
		PdfViewer viewer = PdfViewer.builder()
				.src("/files/report.pdf")
				.annotationsEnabled(true)
				.stampPresets(PdfStamp.APPROVED)
				.saveHandler(UploadHandler.inMemory((metadata, bytes) -> {
					/* no-op */ }))
				.build();

		assertTrue(viewer.getElement().getProperty("annotationsEnabled", false));
		assertTrue(viewer.getElement().getProperty("saveEnabled", false));
		assertEquals("[\"approved\"]", viewer.getElement().getProperty("stampPresets"));
	}

	@Test
	void i18nSerializesToJsonAndEscapesSpecialCharacters() {
		PdfViewerI18n i18n = new PdfViewerI18n().setPrint("Imprimer").setDownload("T\u00e9l\u00e9charger");
		assertEquals("{\"print\":\"Imprimer\",\"download\":\"T\u00e9l\u00e9charger\"}", i18n.toJson());

		assertEquals("{\"print\":\"a\\\"b\\\\c\"}", new PdfViewerI18n().setPrint("a\"b\\c").toJson());
		assertEquals("{\"print\":\"a\\nb\"}", new PdfViewerI18n().setPrint("a\nb").toJson());
		assertEquals("{\"print\":\"a\\u0001b\"}", new PdfViewerI18n().setPrint("a\u0001b").toJson());
		assertEquals("{}", new PdfViewerI18n().toJson());
	}

	@Test
	void i18nNullValueResetsTheKey() {
		PdfViewerI18n i18n = new PdfViewerI18n().setPrint("Imprimer");
		assertEquals("{\"print\":\"Imprimer\"}", i18n.toJson());
		i18n.setPrint(null);
		assertEquals("{}", i18n.toJson());
		assertThrows(IllegalArgumentException.class, () -> i18n.setValue(null, "x"));
	}

	@Test
	void i18nIsAppliedAsJsonProperty() {
		PdfViewer viewer = new PdfViewer();
		viewer.setI18n(new PdfViewerI18n().setPrint("Imprimer"));
		assertEquals("{\"print\":\"Imprimer\"}", viewer.getElement().getProperty("i18n"));
		viewer.setI18n(null);
		assertEquals("{}", viewer.getElement().getProperty("i18n"));
	}

	@Test
	void zoomModesExposeTheExpectedClientValues() {
		assertEquals("auto", PdfZoom.AUTOMATIC.getClientValue());
		assertEquals("page-fit", PdfZoom.PAGE_FIT.getClientValue());
		assertEquals("page-width", PdfZoom.PAGE_WIDTH.getClientValue());
		assertEquals("page-actual", PdfZoom.ACTUAL_SIZE.getClientValue());
	}

}
