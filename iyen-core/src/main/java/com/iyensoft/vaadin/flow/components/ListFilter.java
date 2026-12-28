package com.iyensoft.vaadin.flow.components;

import java.io.Serializable;

import com.holonplatform.core.query.QueryFilter;

/**
 * The criteria a list is filtered by at a given moment, resolved in this order: the filter panel (advanced search,
 * then simple filter), then the chip together with the search text. Nothing set means every row is shown.
 *
 * @param description what is filtering, for the user (e.g. "Advanced search"); {@code null} when nothing is set
 * @param searchText  the search text to pass to the data source, never {@code null}
 * @param filter      the filter to pass to the data source, or {@code null}
 */
public record ListFilter(String description, String searchText, QueryFilter filter) implements Serializable {

    public ListFilter {
        searchText = searchText != null ? searchText : "";
    }

    /** No filter is set: every row is shown. */
    public static ListFilter none() {
        return new ListFilter(null, "", null);
    }

    /** @return true when a filter panel, chip or search text narrows the list */
    public boolean isActive() {
        return description != null;
    }
}
