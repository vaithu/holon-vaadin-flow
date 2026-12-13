package com.holonplatform.vaadin.flow.demo.workflow;

import org.flowable.engine.delegate.DelegateExecution;
import org.springframework.stereotype.Component;

/**
 * The code behind the automatic steps (service tasks) of the invoice approval diagram.
 *
 * <p>The diagram refers to this bean by name from an expression:
 * <pre>
 * &lt;serviceTask id="Activity_MarkApproved"
 *     flowable:expression="${invoiceActions.setStatus(execution, 'APPROVED')}"/&gt;
 * </pre>
 * {@code invoiceActions} is this Spring bean's name and {@code execution} is supplied by the
 * engine. That is the whole link between a box on the diagram and your Java: one method per kind
 * of step, reused by every box that needs it.
 *
 * <p>The invoice is found through the process <em>business key</em>, which is the invoice id the
 * caller started the process with.
 */
@Component("invoiceActions")
public class InvoiceActions {

    private final InvoiceStore store;

    public InvoiceActions(InvoiceStore store) {
        this.store = store;
    }

    /** Moves the invoice to a new status. Called by the "Mark as ..." steps. */
    public void setStatus(DelegateExecution execution, String status) {
        store.setStatus(execution.getProcessInstanceBusinessKey(), Invoice.Status.valueOf(status));
    }

    /** Tells whoever submitted the invoice how it ended. Called by the "Notify creator" step. */
    public void notifyCreator(DelegateExecution execution) {
        String invoiceId = execution.getProcessInstanceBusinessKey();
        String submittedBy = (String) execution.getVariable("submittedBy");
        store.find(invoiceId).ifPresent(invoice -> store.send(submittedBy,
                "Invoice " + invoice.id() + " for " + invoice.customer() + " was "
                + invoice.status().name().toLowerCase().replace('_', ' ') + "."));
    }
}
