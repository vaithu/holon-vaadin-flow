package com.holonplatform.vaadin.flow.demo.jewellery;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.core.query.QuerySort.CompositeQuerySort;
import com.holonplatform.core.query.QuerySort.PathQuerySort;

/** Bounded, read-only fixtures. Unsupported query expressions fail rather than being ignored. */
public final class JewelleryDemoData {

    private static final List<JewelleryPiece> PIECES = List.of(
            piece("JW-1001", "Aurora solitaire ring", "Rings", "18K", "4.8", "2480", "Available", "ring"),
            piece("JW-1002", "Heritage gold necklace", "Necklaces", "22K", "24.6", "3860", "Available", "necklace"),
            piece("JW-1003", "Lotus diamond bangle", "Bangles", "18K", "16.2", "3250", "Reserved", "bangle"),
            piece("JW-1004", "Celeste diamond ring", "Rings", "18K", "5.2", "2940", "Available", "ring"),
            piece("JW-1005", "Everyday gold bangle", "Bangles", "22K", "12.8", "1820", "Available", "bangle"),
            piece("JW-1006", "Heirloom pendant necklace", "Necklaces", "22K", "18.4", "2760", "Inspection", "necklace"));

    /** A fixture-only filter; production sources use ordinary datastore expressions. */
    public record CategoryFilter(String category) implements QueryFilter {
        public CategoryFilter {
            Objects.requireNonNull(category);
        }

        @Override
        public void validate() {
            if (!List.of("Rings", "Necklaces", "Bangles").contains(category)) {
                throw new IllegalArgumentException("Unknown jewellery category: " + category);
            }
        }
    }

    private static JewelleryPiece piece(String id, String name, String category, String purity,
            String weight, String price, String status, String image) {
        return new JewelleryPiece(id, name, category, purity, weight, price, status,
                "jewellery/" + image + ".svg");
    }

    public Stream<JewelleryPiece> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        if (offset < 0 || limit < 0) {
            throw new IllegalArgumentException("Offset and limit must be non-negative");
        }
        return ordered(text, filter, sort).skip(offset).limit(limit);
    }

    public Integer positionOf(JewelleryPiece item, String text, QueryFilter filter, QuerySort sort) {
        List<JewelleryPiece> rows = ordered(text, filter, sort).toList();
        for (int index = 0; index < rows.size(); index++) {
            if (rows.get(index).getId().equals(item.getId())) {
                return index;
            }
        }
        return null;
    }

    private Stream<JewelleryPiece> ordered(String text, QueryFilter filter, QuerySort sort) {
        String needle = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        return PIECES.stream().filter(predicate(filter))
                .filter(p -> (p.getId() + " " + p.getName() + " " + p.getCategory() + " " + p.getPurity()
                        + " " + p.getStatus()).toLowerCase(Locale.ROOT).contains(needle))
                .sorted(comparator(sort).thenComparing(JewelleryPiece::getId));
    }

    public long count(QueryFilter filter) {
        return PIECES.stream().filter(predicate(filter)).count();
    }

    public Optional<JewelleryPiece> find(String id) {
        return PIECES.stream().filter(p -> p.getId().equals(id)).findFirst();
    }

    public Optional<JewelleryPiece> first() {
        return PIECES.stream().findFirst();
    }

    public BigDecimal stockValue() {
        return PIECES.stream().map(JewelleryPiece::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public long countStatus(String status) {
        return PIECES.stream().filter(p -> status.equals(p.getStatus())).count();
    }

    private Predicate<JewelleryPiece> predicate(QueryFilter filter) {
        if (filter == null) {
            return p -> true;
        }
        if (filter instanceof CategoryFilter category) {
            category.validate();
            return p -> category.category().equals(p.getCategory());
        }
        throw new IllegalArgumentException("Unsupported fixture filter: " + filter.getClass().getName());
    }

    private Comparator<JewelleryPiece> comparator(QuerySort sort) {
        if (sort == null) {
            return Comparator.comparing(JewelleryPiece::getId);
        }
        if (sort instanceof CompositeQuerySort composite) {
            return composite.getComposition().stream().map(this::comparator)
                    .reduce((left, right) -> left.thenComparing(right))
                    .orElseGet(() -> Comparator.comparing(JewelleryPiece::getId));
        }
        if (sort instanceof PathQuerySort<?> path) {
            Comparator<JewelleryPiece> comparator = switch (path.getPath().getName()) {
                case "id" -> Comparator.comparing(JewelleryPiece::getId);
                case "name" -> Comparator.comparing(JewelleryPiece::getName);
                case "category" -> Comparator.comparing(JewelleryPiece::getCategory);
                case "purity" -> Comparator.comparing(JewelleryPiece::getPurity);
                case "weight" -> Comparator.comparing(JewelleryPiece::getWeight);
                case "price" -> Comparator.comparing(JewelleryPiece::getPrice);
                case "status" -> Comparator.comparing(JewelleryPiece::getStatus);
                default -> throw new IllegalArgumentException("Unsupported fixture sort: " + path.getPath());
            };
            return path.getDirection() == QuerySort.SortDirection.DESCENDING ? comparator.reversed() : comparator;
        }
        throw new IllegalArgumentException("Unsupported fixture sort: " + sort.getClass().getName());
    }
}
