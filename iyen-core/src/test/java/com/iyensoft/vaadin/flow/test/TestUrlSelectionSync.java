package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.internal.components.masterdetail.UrlSelectionSync;
import com.vaadin.flow.dom.Element;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class TestUrlSelectionSync {

    @Test
    void selectionPreservesRouterHistoryStateAndOtherQueryParameters() {
        Element host = mock(Element.class);
        UrlSelectionSync<String> sync = UrlSelectionSync.<String>builder()
                .idExtractor(id -> id).paramName("productId").build();

        sync.pushId(host, "2", ViewMode.DESKTOP);

        verify(host).executeJs("const p = new URLSearchParams(location.search); p.set($1, $0); "
                + "history.replaceState(history.state, '', location.pathname + '?' + p.toString())",
                "2", "productId");
    }

    @Test
    void clearingPreservesRouterHistoryStateAndOtherQueryParameters() {
        Element host = mock(Element.class);
        UrlSelectionSync<String> sync = UrlSelectionSync.<String>builder().build();

        sync.clearId(host, ViewMode.DESKTOP);

        verify(host).executeJs("const p = new URLSearchParams(location.search); p.delete($0); const q = p.toString(); "
                + "history.replaceState(history.state, '', location.pathname + (q ? '?' + q : ''))", "id");
    }

    @Test
    void mobileSelectionDoesNotChangeHistory() {
        Element host = mock(Element.class);
        UrlSelectionSync<String> sync = UrlSelectionSync.<String>builder().idExtractor(id -> id).build();

        sync.pushId(host, "2", ViewMode.MOBILE);
        sync.clearId(host, ViewMode.MOBILE);

        verifyNoInteractions(host);
    }
}
