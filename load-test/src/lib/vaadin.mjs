/** Resolves when no Vaadin Flow client has a request in flight (or a pending UIDL response). */
export async function waitForVaadinIdle(page, timeout = 60000) {
  await page.waitForFunction(() => {
    const clients = window.Vaadin && window.Vaadin.Flow && window.Vaadin.Flow.clients;
    if (!clients) return false;
    const list = Object.values(clients).filter(c => typeof c.isActive === 'function');
    return list.length > 0 && list.every(c => !c.isActive());
  }, null, { timeout, polling: 50 });
}

/** Rows of a lazily loaded entity list (desktop grid or phone card list) that already contain data. */
export const dataRows = page => page.locator('vaadin-grid-cell-content, .entity-row').filter({ hasText: /\S/ });
