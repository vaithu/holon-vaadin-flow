package com.holonplatform.vaadin.flow.demo.ui.views;

import java.io.Serial;
import java.math.BigDecimal;
import java.util.function.Function;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.vaadin.flow.demo.data.entity.Product;
import com.holonplatform.vaadin.flow.demo.data.io.ProductImportSchema;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.data.provider.CallbackDataProvider;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.GridToolbar;
import com.iyensoft.vaadin.flow.io.components.BulkIoActions;
import com.iyensoft.vaadin.flow.io.engine.BulkExporter;
import com.iyensoft.vaadin.flow.io.engine.BulkImporter;
import com.iyensoft.vaadin.flow.io.engine.BulkTransaction;
import com.iyensoft.vaadin.flow.io.engine.RowSource;
import com.iyensoft.vaadin.flow.io.schema.ValueParseException;

/**
 * Demo for the {@code iyen-io} bulk import/export module, backed by the real JPA
 * {@link Datastore} so the all-or-nothing rollback can actually be observed.
 *
 * <p>
 * Three options appear in the toolbar's overflow menu: download the import template, import a
 * file, and export to a file. All three are generated from one {@link ProductImportSchema}.
 * </p>
 */
@PageTitle("Bulk Import & Export - Holon Demo")
@Route(value = "bulk-import-export", layout = DemoMainLayout.class)
public class BulkImportExportDemoView extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient ProductService productService;
    private final transient Datastore datastore;
    private final transient PlatformTransactionManager transactionManager;

    private String searchText;

    public BulkImportExportDemoView(ProductService productService, Datastore datastore,
            PlatformTransactionManager transactionManager) {
        this.productService = productService;
        this.datastore = datastore;
        this.transactionManager = transactionManager;
        addClassName("app-view");
        add(new H1("Bulk Import & Export"),
                new Paragraph("Load and extract records in bulk, in CSV or Excel, with batched progress and "
                        + "strict all-or-nothing semantics: if one row is wrong, nothing is saved and the user "
                        + "is told which row to fix and what a correct value looks like."),
                new Paragraph(new Span("Looking for the file to fill in? Every import in the application is "
                        + "listed, with its own template, on the "),
                        new RouterLink("Import Templates page", ImportTemplatesDemoView.class),
                        new Span(".")),
                liveExample(), schemaExample(), wiringExample(), failureExample());
    }

    // =========================================================================
    // Live, working example
    // =========================================================================

    private DemoExample liveExample() {
        final Grid<Product> grid = buildGrid();
        final CallbackDataProvider<Product, Void> dataProvider = DataProvider.fromCallbacks(
                query -> productService.fetch(query.getOffset(), query.getLimit(), searchText),
                query -> (int) productService.count(searchText));
        grid.setDataProvider(dataProvider);

        final GridToolbar toolbar = Components.gridToolbar()
                .selectionGrid(grid)
                .searchPlaceholder("Search products…")
                .build();
        toolbar.getSearchField().addValueChangeListener(event -> {
            searchText = event.getValue();
            dataProvider.refreshAll();
        });

        // the three options are added to the toolbar's existing overflow menu, so no change to
        // GridToolbar itself was needed to support them
        BulkIoActions.builder(toolbar, ProductImportSchema.get())
                .importer(this::newImporter)
                .exporter(() -> newExporter(grid))
                .onImported(result -> {
                    dataProvider.refreshAll();
                    if (result.succeeded()) {
                        final Notification notification = Notification.show(
                                "Imported " + result.getRowsWritten() + " product(s).");
                        notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
                    }
                })
                .install();

        final Div preview = new Div(toolbar, grid);
        preview.getStyle().set("display", "grid").set("gap", "var(--lumo-space-s)");

        return new DemoExample("Products — open the ⋮ menu for Import, Export and Template", preview, """
                BulkIoActions.builder(toolbar, ProductImportSchema.get())
                        .importer(() -> BulkImporter.builder(datastore, ProductImportSchema.get())
                                .batchSize(500)
                                // Spring owns the EntityManager, so Spring must own the transaction
                                .transaction(new BulkTransaction() {
                                    public <T> T execute(Function<Handle, T> work) {
                                        return new TransactionTemplate(transactionManager)
                                                .execute(status -> work.apply(status::setRollbackOnly));
                                    }
                                })
                                .rowValidator(row -> { /* business rules */ })
                                .build())
                        .exporter(() -> BulkExporter.builder(ProductImportSchema.get(),
                                        RowSource.query(datastore, ProductImportSchema.get(), currentFilter(), BY_NAME))
                                .batchSize(1000)
                                .build())
                        .onImported(result -> dataProvider.refreshAll())
                        .install();
                """);
    }

    /**
     * Build the importer. Called once per upload, so a long-lived view never holds a stale
     * datastore reference and each attempt gets a clean transaction.
     */
    private BulkImporter newImporter() {
        return BulkImporter.builder(datastore, ProductImportSchema.get())
                .batchSize(500)
                // the EntityManager is container-managed here, so Spring — not the datastore —
                // must own the transaction the import commits or rolls back
                .transaction(springTransaction())
                // business rules the column format cannot express; throwing here fails the whole
                // import and the message is shown to the user against the offending row
                .rowValidator(row -> {
                    final BigDecimal price = row.getValueIfPresent(ProductImportSchema.PRICE).orElse(null);
                    if (price != null && price.signum() < 0) {
                        throw new ValueParseException("the price cannot be negative");
                    }
                })
                .build();
    }

    /**
     * Adapt Spring's transaction manager to the importer's transaction boundary.
     *
     * <p>
     * Without this the import fails with <em>"Not allowed to create transaction on shared
     * EntityManager"</em>, because in a Spring application the {@code EntityManager} behind the
     * datastore is shared and the container owns its transactions.
     * </p>
     */
    private BulkTransaction springTransaction() {
        final PlatformTransactionManager manager = transactionManager;
        return new BulkTransaction() {

            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public <T> T execute(Function<Handle, T> work) {
                return new TransactionTemplate(manager)
                        .execute(status -> work.apply(status::setRollbackOnly));
            }
        };
    }

    /**
     * Build the exporter. Called once per download, so it can capture whatever the user is
     * currently looking at.
     */
    private BulkExporter newExporter(Grid<Product> grid) {
        final RowSource source = grid.getSelectedItems().isEmpty()
                // nothing selected: export everything, sorted so paging cannot repeat or skip rows
                ? RowSource.query(datastore, ProductImportSchema.get(), null, ProductImportSchema.NAME.asc())
                : RowSource.query(datastore, ProductImportSchema.get(),
                        ProductImportSchema.NAME.in(grid.getSelectedItems().stream().map(Product::getName).toList()),
                        ProductImportSchema.NAME.asc());
        return BulkExporter.builder(ProductImportSchema.get(), source).batchSize(1000).build();
    }

    private Grid<Product> buildGrid() {
        final Grid<Product> grid = new Grid<>(Product.class, false);
        grid.addColumn(Product::getName).setHeader("Name").setAutoWidth(true);
        grid.addColumn(Product::getCategory).setHeader("Category").setAutoWidth(true);
        grid.addColumn(Product::getPrice).setHeader("Price").setAutoWidth(true);
        grid.addColumn(product -> product.isActive() ? "Yes" : "No").setHeader("Active").setAutoWidth(true);
        grid.setSelectionMode(Grid.SelectionMode.MULTI);
        grid.setHeight("320px");
        grid.setId("bulk-io-products");
        return grid;
    }

    // =========================================================================
    // Explanatory examples
    // =========================================================================

    private DemoExample schemaExample() {
        return new DemoExample("1. Describe the file once",
                new Paragraph("One ImportSchema drives the template, the importer and the exporter. Parsers, "
                        + "format hints and example values are derived from the property type, so a LocalDate "
                        + "column automatically documents itself as YYYY-MM-DD and rejects anything else. "
                        + "Override any of them per column when the business has its own rules."),
                """
                public static final ImportSchema PRODUCTS = ImportSchema.builder("Product", TARGET)
                        .column(ImportColumn.of(NAME, "Name")
                                .required()
                                .example("Thermal Printer TP-80")
                                .notes("Keep it under 120 characters."))
                        .column(ImportColumn.of(CATEGORY, "Category"))
                        .column(ImportColumn.of(PRICE, "Price")
                                .notes("List price excluding tax."))
                        .column(ImportColumn.of(ACTIVE, "Active").required())
                        .note("One product per row. Matched by column heading, not by position.")
                        .build();

                // id and createdDate are omitted on purpose: the database generates them.
                """);
    }

    private DemoExample wiringExample() {
        return new DemoExample("2. Tell the user what format to use",
                new Paragraph("Nothing is described in prose that could go stale. Both dialogs render the "
                        + "schema on screen — the exact header row, a valid example row, and a per-column "
                        + "breakdown — and the downloadable template carries the same guidance inside the file "
                        + "(a \"How to fill this in\" sheet in Excel, # comment lines in CSV). The export "
                        + "picker explains each format in plain language and shows the file name up front."),
                """
                // Generated from the schema, so it can never describe a format the importer rejects:
                ImportTemplate.write(PRODUCTS, TabularFormat.xlsx(), outputStream);

                // Or let the user download it straight from the toolbar menu:
                BulkIoActions.downloadTemplate(PRODUCTS, TabularFormat.xlsx());

                // Exports round-trip: values are written in exactly the format the importer parses,
                // so a customer can export, edit in Excel, and import the same file straight back.
                """);
    }

    private DemoExample failureExample() {
        return new DemoExample("3. All or nothing, with a precise error",
                new Paragraph("The whole import runs in one Datastore transaction. The first problem — a bad "
                        + "cell, a missing required value, a missing column, a rowValidator rejection or a "
                        + "database constraint — stops everything and rolls back, including batches that had "
                        + "already been written. Because batched inserts fail per batch rather than per row, a "
                        + "database rejection triggers a second diagnostic pass with batchSize 1, in its own "
                        + "always-rolled-back transaction, purely to name the exact offending row. Try it: "
                        + "upload the template with 'many' in the Price column."),
                """
                BulkImportResult result = importer.importFrom(file, TabularFormat.xlsx(), listener);

                if (!result.succeeded()) {
                    ImportRowException failure = result.getFailure().orElseThrow();
                    failure.getRowNumber();     // 4  — the row number as the user sees it in Excel
                    failure.getColumnHeader();  // "Price"
                    failure.getRawValue();      // "many"
                    failure.getHowToFix();      // "Enter a decimal number, '.' as the decimal separator…"
                    failure.getExample();       // "249.00"
                }
                // Nothing was saved. result.getRowsWritten() is irrelevant here: the transaction
                // was marked rollback-only before it could commit.
                """);
    }

}
