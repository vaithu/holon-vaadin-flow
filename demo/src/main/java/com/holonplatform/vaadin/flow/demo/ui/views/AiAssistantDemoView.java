package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;
import java.util.function.Predicate;

import org.springframework.ai.chat.model.ChatModel;

import com.holonplatform.vaadin.flow.ai.components.AIAssistant;
import com.holonplatform.vaadin.flow.ai.datastore.AITool;
import com.holonplatform.vaadin.flow.ai.datastore.DatastoreAIController;
import com.holonplatform.vaadin.flow.ai.datastore.DialogActionConfirmer;
import com.holonplatform.vaadin.flow.demo.ai.CustomerAiTools;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.ai.provider.SpringAILLMProvider;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * AI assistant on Spring AI (a local Ollama model, see {@code application.properties}). It reads customers freely and
 * can change them on request, but only when the user holds {@value CustomerAiTools#WRITE}, and only after the user
 * confirms the exact action in a dialog. Without the permission the model is told the action is not allowed.
 * <p>
 * The demo has no login, so the permission is a checkbox; a real application resolves it from its
 * {@code AuthContext} in {@code withPermissions(...)}.
 */
@PageTitle("AI assistant – Holon Demo")
@Route(value = "ai-assistant", layout = DemoMainLayout.class)
public class AiAssistantDemoView extends Layout {

    private static final String SYSTEM_PROMPT = """
            You are an assistant for the customer module of a CRM. Use the tools to look up and change customers; \
            never guess customer data. To change several customers, use Customer_setStatusBulk once instead of many \
            single calls. Changes are confirmed by the user and may be refused or not permitted: if a tool says so, \
            tell the user plainly and do not retry. Answer concisely.""";

    public AiAssistantDemoView(ChatModel chatModel, CustomerService customers) {
        setDisplay(Display.FLEX);
        setFlexDirection(FlexDirection.COLUMN);
        setGap(Gap.MEDIUM);
        addClassName(CssClasses.CLASS_PADDING_MEDIUM);
        setSizeFull();

        Checkbox canWrite = new Checkbox("I may let the assistant change customers (" + CustomerAiTools.WRITE + ")");
        add(canWrite, new Paragraph("Try: \"list customers on Churn-risk\", then \"move all Onboarding customers to "
                + "Active\". Each change asks you to confirm."));

        List<AITool> tools = CustomerAiTools.create(customers);
        DatastoreAIController.Builder controller = DatastoreAIController.builder()
                .withPermissions(() -> {
                    boolean granted = canWrite.getValue();
                    Predicate<String> permitted = permission -> granted && CustomerAiTools.WRITE.equals(permission);
                    return permitted;
                }).withConfirmer(new DialogActionConfirmer(UI.getCurrent()));
        tools.forEach(controller::withTool);

        // A provider keeps the conversation: one per view, never shared between users.
        AIAssistant assistant = AIAssistant.builder(new SpringAILLMProvider(chatModel), SYSTEM_PROMPT)
                .withController(controller.build()).fullSize().build();
        add(assistant);
        setFlexGrow(assistant);
    }

}
