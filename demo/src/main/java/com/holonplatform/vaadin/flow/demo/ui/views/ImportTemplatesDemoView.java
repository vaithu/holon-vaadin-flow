package com.holonplatform.vaadin.flow.demo.ui.views;

import java.io.Serial;

import com.holonplatform.vaadin.flow.demo.data.io.CustomerOrderImportSchema;
import com.holonplatform.vaadin.flow.demo.data.io.ProductImportSchema;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import com.iyensoft.vaadin.flow.io.catalog.ImportTemplateCatalog;
import com.iyensoft.vaadin.flow.io.components.ImportTemplateGallery;

/**
 * A self-service "where do I get the spreadsheet?" page: every import the application offers,
 * each with its own template and an on-screen description of the file it accepts.
 *
 * <p>
 * Once an application can import more than one kind of record, putting the template behind the
 * import button is no longer enough — the user has to already be on the right screen to find it.
 * A catalogue page solves that by answering the question in one place, and because every entry is
 * built from the same {@code ImportSchema} the importer validates against, it can never advertise
 * a format that would then be rejected.
 * </p>
 */
@PageTitle("Import Templates - Holon Demo")
@Route(value = "import-templates", layout = DemoMainLayout.class)
public class ImportTemplatesDemoView extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * The one place the application declares what it can import. In a real application this would
     * typically be a Spring bean so that each feature module can contribute its own entry.
     */
    private static final ImportTemplateCatalog CATALOG = ImportTemplateCatalog.builder()
            .entry(ProductImportSchema.get(),
                    "Everything you sell: name, category, price and whether it is still available.",
                    "Bulk Import & Export view")
            .entry(CustomerOrderImportSchema.get(),
                    "Orders placed by your customers, for loading history from a previous system.")
            .build();

    public ImportTemplatesDemoView() {
        addClassName("app-view");
        add(new H1("Import Templates"),
                new Paragraph("Pick the kind of record you want to load, download the template, fill it in "
                        + "and upload it from the matching screen. Each template already contains the exact "
                        + "header row, an example row and a sheet explaining every column."),
                galleryExample(), catalogExample());
    }

    private DemoExample galleryExample() {
        final Div preview = new Div(new ImportTemplateGallery(CATALOG));
        preview.setWidthFull();
        return new DemoExample("Every import in the application", preview, """
                ImportTemplateCatalog catalog = ImportTemplateCatalog.builder()
                        .entry(ProductImportSchema.get(), "Everything you sell.", "Products view")
                        .entry(CustomerOrderImportSchema.get(), "Orders placed by your customers.", "Orders view")
                        .build();

                add(new ImportTemplateGallery(catalog));
                """);
    }

    private DemoExample catalogExample() {
        final Div body = new Div(new Paragraph(
                "The gallery is generated entirely from the schemas, so adding an import to the catalogue is "
                        + "the only step needed to publish its template — there is no second description to keep "
                        + "in sync. The same schema also drives the importer's validation and the exporter's "
                        + "output, which is demonstrated on the "),
                new RouterLink("Bulk Import & Export page", BulkImportExportDemoView.class));
        return new DemoExample("Why a catalogue instead of a template per screen", body, """
                // the gallery derives everything it shows from the schema
                schema.getEntityLabel();   // the card title
                schema.getHeaders();       // the header row of the template, and the search index
                schema.getColumns();       // required flags, format hints, examples and notes
                schema.getExampleRow();    // the filled-in example row

                // and the archive link simply writes one template per schema into a zip
                ImportTemplate.writeArchive(catalog.getSchemas(), TabularFormat.xlsx(), out);
                """);
    }

}
