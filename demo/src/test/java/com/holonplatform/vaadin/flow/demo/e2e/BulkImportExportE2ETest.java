package com.holonplatform.vaadin.flow.demo.e2e;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.imageio.ImageIO;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.FileChooser;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end walkthrough of the bulk import/export view against a live demo application at
 * {@code http://localhost:8080}.
 *
 * <p>
 * Designed to be watched. Run it headed and slowed down so each step is visible, with a caption
 * banner painted into the page describing what is happening:
 * </p>
 *
 * <pre>
 * mvn -pl demo test -De2e=true -Dtest=BulkImportExportE2ETest \
 *     -De2e.headless=false -De2e.slowmo=900 -De2e.beat=1800
 * </pre>
 *
 * <p>
 * For CI, drop the presentation flags — it then runs headless at full speed:
 * {@code mvn -pl demo test -De2e=true -Dtest=BulkImportExportE2ETest -De2e.headless=true -De2e.slowmo=0 -De2e.beat=0}.
 * </p>
 *
 * <p>
 * The tests are skipped unless {@code -De2e=true} is set, so an ordinary build never fails just
 * because no application happens to be running.
 * </p>
 *
 * <h2>Test data</h2>
 * <p>
 * Every product this test creates is named with a unique {@code E2E-<runId>} prefix so it can be
 * found and asserted on without touching the seeded demo catalogue. The demo application stores
 * everything in an in-memory H2 database created fresh on each start
 * ({@code jdbc:h2:mem:demodb}, {@code ddl-auto=create-drop}), and the view offers no delete
 * affordance, so those rows are discarded when the app stops rather than deleted through the UI.
 * </p>
 */
@EnabledIfSystemProperty(named = "e2e", matches = "true")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Bulk import & export — live walkthrough")
class BulkImportExportE2ETest {

    private static final String BASE_URL = System.getenv().getOrDefault("APP_URL",
            System.getProperty("e2e.baseUrl", "http://localhost:8080"));
    private static final String VIEW_URL = BASE_URL + "/bulk-import-export";

    /** The catalogue page listing every import the application offers. */
    private static final String TEMPLATES_URL = BASE_URL + "/import-templates";

    /** Headed by default, because the point of this test is to be watched. */
    private static final boolean HEADLESS = Boolean.parseBoolean(System.getProperty("e2e.headless", "false"));
    /** Milliseconds Playwright waits between individual actions, so clicks are followable. */
    private static final double SLOW_MO = Double.parseDouble(System.getProperty("e2e.slowmo", "700"));
    /**
     * Milliseconds each narration caption stays on screen before the next step. This is
     * presentation pacing only — it is never used to wait for the application, which is always
     * synchronised through assertions and {@code waitFor*}.
     */
    private static final long BEAT = Long.parseLong(System.getProperty("e2e.beat", "1500"));

    private static final Path DOWNLOADS = Paths.get("target", "e2e-downloads");
    private static final Path SNAPSHOT_DIR = Paths.get("src", "test", "resources", "e2e-snapshots");

    /**
     * Default action timeout. Generous because a Vaadin application started with
     * {@code spring-boot:run} serves unbundled modules through Vite, so the first paint after a
     * cold asset cache is far slower than a production build.
     */
    private static final double TIMEOUT = Double.parseDouble(System.getProperty("e2e.timeout", "90000"));

    /** Share of pixels allowed to differ from the baseline before a snapshot is a failure. */
    private static final double MAX_DIFF_PIXEL_RATIO = 0.01;
    /** Per-channel difference treated as identical, absorbing sub-pixel antialiasing. */
    private static final int CHANNEL_TOLERANCE = 8;

    /** Tags every row this run creates, so assertions never collide with the seeded catalogue. */
    private static final String RUN_ID = "E2E-" + System.currentTimeMillis();

    private static Playwright playwright;
    private static Browser browser;
    private static BrowserContext context;

    private Page page;

    @BeforeAll
    static void launchBrowser() throws Exception {
        Files.createDirectories(DOWNLOADS);
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setHeadless(HEADLESS)
                .setSlowMo(SLOW_MO));
        // one shared context for the whole class: a fresh context starts with an empty HTTP
        // cache, and re-fetching every dev-mode module costs more than the isolation is worth
        // for an application that has no login or per-user state
        context = browser.newContext(new Browser.NewContextOptions()
                // fixed viewport keeps visual snapshots deterministic across machines
                .setViewportSize(1440, 960)
                .setAcceptDownloads(true));
        context.setDefaultTimeout(TIMEOUT);
        context.setDefaultNavigationTimeout(TIMEOUT);
        warmUp();
    }

    /** Pay the dev-mode frontend compilation cost once, before the first test is timed. */
    private static void warmUp() {
        Page warmUpPage = context.newPage();
        try {
            warmUpPage.navigate(VIEW_URL);
            warmUpPage.getByRole(AriaRole.HEADING,
                    new Page.GetByRoleOptions().setName("Bulk Import & Export")).waitFor();
            say("Application is up and the view renders: " + VIEW_URL);
        } finally {
            warmUpPage.close();
        }
    }

    @AfterAll
    static void closeBrowser() {
        if (context != null) {
            context.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    @BeforeEach
    void newPage() {
        page = context.newPage();
    }

    @AfterEach
    void closePage() {
        if (page != null) {
            page.close();
        }
    }

    // =========================================================================
    // 1 — the customer learns the required format
    // =========================================================================

    @Test
    @Order(1)
    @DisplayName("The template and the on-screen preview tell the customer exactly what to send")
    void customerCanDiscoverTheRequiredFormat() throws Exception {
        openView();

        narrate("Three bulk options live in the toolbar's gear menu");
        openOptionsMenu();
        assertThat(menuItem("Import Products")).isVisible();
        assertThat(menuItem("Export Products")).isVisible();
        assertThat(templateLink()).isVisible();

        narrate("Option 3 - download the import template, so the customer never has to guess");
        Download download = page.waitForDownload(() -> templateLink().click());
        Path template = DOWNLOADS.resolve(download.suggestedFilename());
        download.saveAs(template);

        assertTrue(download.suggestedFilename().endsWith(".xlsx"),
                "The template should be an Excel workbook, was " + download.suggestedFilename());
        assertTrue(Files.size(template) > 0, "The downloaded template is empty");
        say("   saved " + template.toAbsolutePath() + " (" + Files.size(template) + " bytes)");

        narrate("The same format is also explained on screen, generated from the very same schema");
        openOptionsMenu();
        menuItem("Import Products").click();
        Locator dialog = awaitDialog("Import Product records");
        assertThat(dialogOverlay()).isVisible();

        formatPanel("Import Product records").click();
        assertThat(textInDialog("Import Product records", "Thermal Printer TP-80")).isVisible();
        assertThat(textInDialog("Import Product records", "all or nothing")).isVisible();

        snapshot("import-dialog-format-preview.png");

        narrate("Nothing to guess: header row, a valid example row and per-column rules");
        page.getByRole(AriaRole.BUTTON, named("Close")).click();
    }

    // =========================================================================
    // 2 — one bad row stops everything and is pinpointed
    // =========================================================================

    @Test
    @Order(2)
    @DisplayName("A single bad row rolls the whole import back and names the offending cell")
    void oneBadRowRollsTheWholeImportBack() throws Exception {
        openView();

        narrate("First the honest case: a file whose THIRD row has a price of 'many'");
        Path badFile = writeCsv("bad-import.csv",
                "Name,Category,Price,Active",
                row("Rollback Widget A", "9.99"),
                row("Rollback Widget B", "19.99"),
                row("Rollback Widget C", "many"),
                row("Rollback Widget D", "39.99"));
        say("   " + badFile.toAbsolutePath());

        openImportDialog();
        narrate("Uploading 4 rows - rows 1 and 2 are perfectly valid");
        upload(badFile);

        Locator dialog = dialogBody("Import Product records");
        textInDialog("Import Product records", "Nothing was imported.").waitFor();

        narrate("All or nothing: the valid rows were written, then undone along with the bad one");
        assertThat(textInDialog("Import Product records", "Every change was undone")).isVisible();
        String report = dialogText("Import Product records");
        say("   report: " + report);
        assertTrue(report.contains("Price"), "The report must name the offending column:\n" + report);
        assertTrue(report.contains("many"), "The report must quote the value found:\n" + report);
        assertTrue(report.contains("How to fix it"), "The report must say how to correct it:\n" + report);

        snapshot("import-failure-report.png");

        narrate("The report names the row, the column, the value found, and how to fix it");
        page.getByRole(AriaRole.BUTTON, named("Close")).click();

        narrate("Proof of the rollback: not one of those four products reached the database");
        assertEquals(0, rowsMatching("Rollback Widget"),
                "A failed import must leave no trace, but some rows survived");
    }

    // =========================================================================
    // 3 — the happy path, with progress
    // =========================================================================

    @Test
    @Order(3)
    @DisplayName("A valid file imports in batches, reports progress, and the grid picks it up")
    void validFileImportsAndShowsProgress() throws Exception {
        openView();

        narrate("Now the same file with the price corrected");
        Path goodFile = writeCsv("good-import.csv",
                "Name,Category,Price,Active",
                row(RUN_ID + " Thermal Printer", "249.00"),
                row(RUN_ID + " Barcode Scanner", "129.50"),
                row(RUN_ID + " Receipt Roll", "4.25"));

        openImportDialog();
        narrate("Watch the progress bar: rows are read, batched, and written");
        upload(goodFile);

        Locator dialog = dialogBody("Import Product records");
        textInDialog("Import Product records", "Imported 3 Product record(s).").waitFor();

        assertThat(textInDialog("Import Product records", "Read 3 row(s)")).isVisible();
        say("   " + dialogText("Import Product records"));
        snapshot("import-success-report.png");

        narrate("Done - the button even changes from Close to Done");
        page.getByRole(AriaRole.BUTTON, named("Done")).click();

        narrate("The grid refreshed itself: all three products are there");
        assertEquals(3, rowsMatching(RUN_ID),
                "The three imported products should be visible in the grid");
        snapshot("grid-after-import.png");
    }

    // =========================================================================
    // 4 — export, in a format that can be imported straight back
    // =========================================================================

    @Test
    @Order(4)
    @DisplayName("Export writes a file in exactly the format the importer accepts")
    void exportProducesAReImportableFile() throws Exception {
        openView();

        narrate("Option 2 - export. The picker explains each format in plain language");
        openOptionsMenu();
        menuItem("Export Products").click();

        Locator dialog = awaitDialog("Export Product records");        assertThat(dialogOverlay()).isVisible();
        assertThat(textInDialog("Export Product records", "You will get:")).isVisible();

        narrate("Choosing CSV updates the description and the file name you will receive");
        // the radio's ARIA role sits on an input inside the component's shadow root, where its
        // accessible name is not resolvable, so match the component by its visible label instead
        dialog.locator("vaadin-radio-button").filter(new Locator.FilterOptions().setHasText("CSV")).first().click();
        assertThat(textInDialog("Export Product records", "You will get: product-export.csv")).isVisible();
        snapshot("export-dialog-csv.png");

        narrate("Exporting every matching record - not just the page on screen");
        Download download = page.waitForDownload(
                () -> dialog.getByRole(AriaRole.BUTTON, namedIn("Export to CSV")).first().click());
        Path exported = DOWNLOADS.resolve(download.suggestedFilename());
        download.saveAs(exported);

        String content = Files.readString(exported, StandardCharsets.UTF_8);
        say("   saved " + exported.toAbsolutePath() + " (" + Files.size(exported) + " bytes)");

        narrate("The export carries the column instructions and the header the importer expects");
        assertTrue(content.contains("Name,Category,Price,Active"),
                "The exported file must contain the schema's header row:\n" + firstLines(content, 15));
        assertTrue(content.contains("Thermal Printer"),
                "Products imported in the previous step should be in the export:\n" + firstLines(content, 15));
        assertTrue(content.contains("249.0"),
                "Prices must round-trip in the format the importer parses:\n" + firstLines(content, 15));

        narrate("Which means the customer can export, edit in Excel, and import it straight back");
    }

    // =========================================================================
    // 5 — the template catalogue answers "which file do I fill in?" in one place
    // =========================================================================

    @Test
    @Order(5)
    @DisplayName("The templates page offers a template for every import the application has")
    void templatesPageListsEveryImport() throws Exception {
        openTemplatesView();

        narrate("One card per import, each explaining what it loads and how many columns it needs");
        assertThat(page.getByRole(AriaRole.HEADING, named("Product"))).isVisible();
        assertThat(page.getByRole(AriaRole.HEADING, named("Sales order"))).isVisible();
        assertThat(page.getByText("of them required").first()).isVisible();

        narrate("Every card carries its own template, in both formats");
        Locator orderCard = page.locator("[data-import-key='sales-order']");
        Download download = page.waitForDownload(
                () -> orderCard.getByText("Excel template (.xlsx)").first().click());
        Path template = DOWNLOADS.resolve(download.suggestedFilename());
        download.saveAs(template);

        assertEquals("sales-order-import-template.xlsx", download.suggestedFilename(),
                "Each template should be named after the records it loads");
        assertTrue(Files.size(template) > 0, "The downloaded template is empty");
        say("   saved " + template.toAbsolutePath() + " (" + Files.size(template) + " bytes)");

        narrate("The same format description as the import dialog, without leaving the page");
        orderCard.locator("vaadin-details").first().click();
        assertThat(orderCard.getByText("SO-2024-0117").first()).isVisible();
        snapshot("import-templates-page.png");

        narrate("And the whole set in one zip, for the customer who wants everything at once");
        Download archive = page.waitForDownload(
                () -> page.getByText("Download all Excel templates (.zip)").first().click());
        Path zip = DOWNLOADS.resolve(archive.suggestedFilename());
        archive.saveAs(zip);

        assertEquals("import-templates-xlsx.zip", archive.suggestedFilename());
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            List<String> names = new ArrayList<>();
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                names.add(entry.getName());
                assertTrue(in.readAllBytes().length > 0, "Template " + entry.getName() + " is empty");
            }
            say("   archive holds " + names);
            assertEquals(2, names.size(), "The archive should hold one template per import: " + names);
        }

        narrate("So nobody has to ask which spreadsheet to fill in, or where to find it");
    }

    // =========================================================================
    // Steps
    // =========================================================================

    private void openView() {
        page.navigate(VIEW_URL);
        // the heading and the toolbar are the real readiness signals; a URL glob is not, because
        // the router swaps views without a document navigation
        page.getByRole(AriaRole.HEADING, named("Bulk Import & Export")).waitFor();
        page.getByRole(AriaRole.BUTTON, named("Grid options")).first().waitFor();
        page.getByRole(AriaRole.ROW).first().waitFor();
        installNarrationBanner();
        narrate("Bulk Import & Export - " + VIEW_URL);
    }

    private void openTemplatesView() {
        page.navigate(TEMPLATES_URL);
        page.getByRole(AriaRole.HEADING, named("Import Templates")).waitFor();
        installNarrationBanner();
        narrate("Import Templates - " + TEMPLATES_URL);
    }

    private void openOptionsMenu() {        page.getByRole(AriaRole.BUTTON, named("Grid options")).first().click();
    }

    private void openImportDialog() {
        openOptionsMenu();
        menuItem("Import Products").click();
        awaitDialog("Import Product records");
    }

    private void upload(Path file) {
        FileChooser chooser = page.waitForFileChooser(
                () -> page.getByRole(AriaRole.BUTTON, named("Upload File")).click());
        chooser.setFiles(file);
    }

    /**
     * Count the grid rows matching a text, filtering the grid through the toolbar's search field
     * first. Filtering avoids any dependency on how many rows the virtualised grid viewport
     * happens to have rendered.
     *
     * <p>
     * Cells are counted rather than rows: a Vaadin grid row is a {@code <tr>} inside the
     * component's shadow root whose text is supplied by slotted
     * {@code <vaadin-grid-cell-content>} elements, so the row element itself contains no text to
     * match on.
     * </p>
     */
    private int rowsMatching(String text) {
        Locator search = page.getByLabel("Search").first();
        search.fill(text);
        search.press("Enter");
        Locator cells = page.locator("#bulk-io-products vaadin-grid-cell-content:visible")
                .filter(new Locator.FilterOptions().setHasText(text));
        // the grid re-renders asynchronously; give the first cell a chance to appear before
        // counting, while still tolerating the legitimate zero-result case
        try {
            cells.first().waitFor(new Locator.WaitForOptions().setTimeout(4000));
        } catch (RuntimeException expectedWhenNoMatches) {
            say("   no grid rows matched '" + text + "'");
        }
        int count = cells.count();
        say("   grid shows " + count + " row(s) matching '" + text + "'");
        return count;
    }

    // =========================================================================
    // Locator helpers
    // =========================================================================

    private Page.GetByRoleOptions named(String name) {
        return new Page.GetByRoleOptions().setName(name);
    }

    private Locator.GetByRoleOptions namedIn(String name) {
        return new Locator.GetByRoleOptions().setName(name);
    }

    private Locator menuItem(String name) {
        return page.getByRole(AriaRole.MENUITEM, named(name));
    }

    private Locator templateLink() {
        return page.getByRole(AriaRole.LINK, named("Download import template"));
    }

    /**
     * Locate an open dialog by its accessible title.
     *
     * <p>
     * Vaadin keeps the dialog's content in the light DOM of the {@code <vaadin-dialog>} element
     * but paints it through a separate {@code <vaadin-dialog-overlay>}, which leaves the host
     * itself with a zero-sized box. The host is therefore the right element to assert openness
     * on, but never the right element to assert visibility on - use {@link #dialogOverlay()} for
     * that, and {@link #dialogBody(String)} to reach the content.
     * </p>
     */
    private Locator dialogTitled(String title) {
        return page.locator("vaadin-dialog[opened][aria-label=\"" + title + "\"]");
    }

    /** The element that actually paints the open dialog, and so the one the user can see. */
    private Locator dialogOverlay() {
        return page.locator("vaadin-dialog-overlay[opened]").first();
    }

    /**
     * The content scope of the open dialog.
     *
     * <p>
     * Where the content lives depends on how the dialog was built: content added as children
     * stays in the light DOM of the {@code <vaadin-dialog>} host and is only slotted into the
     * overlay, while content supplied through a renderer is created inside the overlay itself.
     * Both elements are therefore in scope; only one of them ever holds a given piece of text.
     * </p>
     */
    private Locator dialogBody(String title) {
        return page.locator("vaadin-dialog[opened][aria-label=\"" + title + "\"], vaadin-dialog-overlay[opened]");
    }

    /** Find a piece of text anywhere in the open dialog. */
    private Locator textInDialog(String title, String text) {
        return dialogBody(title).getByText(text).first();
    }

    /** The whole visible text of the open dialog, whitespace-normalised. */
    private String dialogText(String title) {
        return String.join(" ", dialogBody(title).allInnerTexts()).replaceAll("\\s+", " ").trim();
    }

    /**
     * Expand the collapsible "what the file must look like" panel.
     *
     * <p>
     * Its summary text is rendered inside the component's shadow root rather than as a text node,
     * so it cannot be found by text; the collapsed panel is just the summary, so clicking the
     * component itself is both simpler and more robust.
     * </p>
     */
    private Locator formatPanel(String dialogTitle) {
        return dialogBody(dialogTitle).locator("vaadin-details").first();
    }

    /** Wait for a dialog to be open and painted, and return its content scope. */
    private Locator awaitDialog(String title) {
        dialogTitled(title).waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.ATTACHED));
        dialogOverlay().waitFor();
        return dialogBody(title);
    }

    // =========================================================================
    // Visual regression
    // =========================================================================

    /**
     * Compare a stable view state against a committed baseline PNG in
     * {@code src/test/resources/e2e-snapshots}.
     *
     * <p>
     * Playwright's Java binding has no {@code hasScreenshot} assertion (it exists only in the
     * Node binding), so the comparison is done here: same size, and no more than
     * {@value #MAX_DIFF_PIXEL_RATIO} of the pixels differing beyond a small per-channel
     * tolerance, which absorbs sub-pixel and GPU rendering differences across machines.
     * </p>
     *
     * <p>
     * Create or refresh baselines with {@code -De2e.snapshots=true -De2e.snapshotsUpdate=true},
     * then commit the PNGs. Comparison runs only when {@code -De2e.snapshots=true}, so a demo
     * run on a machine without baselines is not derailed by them.
     * </p>
     */
    private void snapshot(String fileName) {
        if (!Boolean.parseBoolean(System.getProperty("e2e.snapshots", "false"))) {
            return;
        }
        maskDynamicRegions();
        byte[] actual = page.screenshot(new Page.ScreenshotOptions().setFullPage(false));
        unmaskDynamicRegions();

        Path baseline = SNAPSHOT_DIR.resolve(fileName);
        try {
            if (Boolean.parseBoolean(System.getProperty("e2e.snapshotsUpdate", "false"))
                    || !Files.exists(baseline)) {
                Files.createDirectories(SNAPSHOT_DIR);
                Files.write(baseline, actual);
                say("   baseline written: " + baseline.toAbsolutePath());
                return;
            }
            Path actualFile = DOWNLOADS.resolve("actual-" + fileName);
            Files.write(actualFile, actual);

            BufferedImage expectedImage = ImageIO.read(baseline.toFile());
            BufferedImage actualImage = ImageIO.read(actualFile.toFile());
            assertEquals(expectedImage.getWidth() + "x" + expectedImage.getHeight(),
                    actualImage.getWidth() + "x" + actualImage.getHeight(),
                    "Snapshot " + fileName + " changed size; actual at " + actualFile.toAbsolutePath());

            double ratio = diffPixelRatio(expectedImage, actualImage);
            say(String.format(Locale.ROOT, "   snapshot %s differs by %.4f%%", fileName, ratio * 100));
            assertTrue(ratio <= MAX_DIFF_PIXEL_RATIO, String.format(Locale.ROOT,
                    "Snapshot %s differs by %.2f%% (tolerance %.2f%%); actual at %s",
                    fileName, ratio * 100, MAX_DIFF_PIXEL_RATIO * 100, actualFile.toAbsolutePath()));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not compare snapshot " + fileName, e);
        }
    }

    private static double diffPixelRatio(BufferedImage expected, BufferedImage actual) {
        long differing = 0;
        final long total = (long) expected.getWidth() * expected.getHeight();
        for (int y = 0; y < expected.getHeight(); y++) {
            for (int x = 0; x < expected.getWidth(); x++) {
                if (!similar(expected.getRGB(x, y), actual.getRGB(x, y))) {
                    differing++;
                }
            }
        }
        return total == 0 ? 0d : (double) differing / total;
    }

    private static boolean similar(int left, int right) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs(((left >> shift) & 0xFF) - ((right >> shift) & 0xFF)) > CHANNEL_TOLERANCE) {
                return false;
            }
        }
        return true;
    }

    /**
     * Hide everything that legitimately changes between runs — the narration caption, import
     * timings and the generated run id — so they cannot produce false snapshot failures.
     */
    private void maskDynamicRegions() {
        page.evaluate("""
                window.__e2eMasked = [];
                const banner = document.getElementById('e2e-banner');
                if (banner) { window.__e2eMasked.push(banner); }
                const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
                const dynamic = /E2E-\\d{6,}|\\d+ ms/;
                for (let node = walker.nextNode(); node; node = walker.nextNode()) {
                  if (dynamic.test(node.textContent) && node.parentElement) {
                    window.__e2eMasked.push(node.parentElement);
                  }
                }
                window.__e2eMasked.forEach(el => { el.dataset.e2eWas = el.style.visibility;
                                                   el.style.visibility = 'hidden'; });
                """);
    }

    private void unmaskDynamicRegions() {
        page.evaluate("""
                (window.__e2eMasked || []).forEach(el => { el.style.visibility = el.dataset.e2eWas || ''; });
                window.__e2eMasked = [];
                """);
    }

    // =========================================================================
    // Narration — console commentary plus an on-page caption
    // =========================================================================

    private static final String BANNER_SCRIPT = """
            window.__e2eBanner = (text) => {
              let el = document.getElementById('e2e-banner');
              if (!el) {
                el = document.createElement('div');
                el.id = 'e2e-banner';
                el.style.cssText = 'position:fixed;left:0;right:0;bottom:0;z-index:2147483647;'
                  + 'background:#111827;color:#f9fafb;font:600 16px/1.5 system-ui,sans-serif;'
                  + 'padding:14px 22px;box-shadow:0 -4px 18px rgba(0,0,0,.35);pointer-events:none;';
                document.body.appendChild(el);
              }
              el.textContent = text;
            };
            """;

    private void installNarrationBanner() {
        page.evaluate(BANNER_SCRIPT);
    }

    /**
     * Describe the next step, in the console and as a caption at the foot of the browser window.
     */
    private void narrate(String message) {
        say("> " + message);
        try {
            page.evaluate("text => window.__e2eBanner && window.__e2eBanner(text)", message);
        } catch (RuntimeException ignoredDuringNavigation) {
            // the caption is cosmetic; it must never fail a test
        }
        beat();
    }

    private static void say(String message) {
        System.out.println(message);
    }

    /**
     * Hold the current caption on screen long enough to read. Presentation pacing only: set
     * {@code -De2e.beat=0} for CI, where nothing is watching.
     */
    private void beat() {
        if (BEAT <= 0) {
            return;
        }
        page.waitForTimeout(BEAT);
    }

    // =========================================================================
    // Test data
    // =========================================================================

    private Path writeCsv(String name, String... lines) throws Exception {
        Path file = DOWNLOADS.resolve(name);
        Files.writeString(file, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
        return file;
    }

    private String row(String productName, String price) {
        return String.format(Locale.ROOT, "%s,E2E Fixtures,%s,true", productName, price);
    }

    private static String firstLines(String content, int count) {
        return content.lines().limit(count).reduce("", (a, b) -> a + "\n" + b);
    }

}
