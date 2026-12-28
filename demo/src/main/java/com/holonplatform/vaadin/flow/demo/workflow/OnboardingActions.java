package com.holonplatform.vaadin.flow.demo.workflow;

import org.flowable.engine.delegate.DelegateExecution;
import org.springframework.stereotype.Component;

/** The code behind the automatic steps of the employee onboarding diagram. */
@Component("onboardingActions")
public class OnboardingActions {

    private final OnboardingStore store;

    public OnboardingActions(OnboardingStore store) {
        this.store = store;
    }

    public void setStatus(DelegateExecution execution, String status) {
        store.setStatus(execution.getProcessInstanceBusinessKey(), OnboardingStore.Status.valueOf(status));
    }

    /** Runs only after the join, i.e. once IT, HR and Facilities have all finished. */
    public void welcome(DelegateExecution execution) {
        String hireId = execution.getProcessInstanceBusinessKey();
        store.setStatus(hireId, OnboardingStore.Status.READY);
        String submittedBy = (String) execution.getVariable("submittedBy");
        store.find(hireId).ifPresent(hire -> {
            store.send(hire.name(), "Welcome " + hire.name() + "! Your laptop, contract and desk are ready.");
            store.send(submittedBy, hire.name() + " (" + hire.id() + ") is ready for day one.");
        });
    }
}
