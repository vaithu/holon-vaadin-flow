package com.holonplatform.vaadin.flow.demo.ai;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.vaadin.flow.ai.datastore.AITool;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.entity.CustomerModel;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.vaadin.flow.component.ai.provider.ToolException;

import tools.jackson.databind.JsonNode;

/**
 * The customer tools the demo assistant can call: one read-only and two writes. The writes need the
 * {@value #WRITE} permission and are confirmed by the user before they run; the bulk one is the "repetitive task"
 * helper and touches at most {@value #BULK_LIMIT} customers per call.
 */
public final class CustomerAiTools {

    /** The permission a user needs to let the assistant change customers. */
    public static final String WRITE = "customer:write";

    private static final int BULK_LIMIT = 25;
    private static final int READ_LIMIT = 10;
    private static final Set<String> STATUSES = Set.of("Active", "Onboarding", "Churn-risk", "Paused");

    private CustomerAiTools() {
    }

    public static List<AITool> create(CustomerService customers) {
        return List.of(search(customers), setStatus(customers), setStatusBulk(customers));
    }

    private static AITool search(CustomerService customers) {
        return new Tool("Customer_search",
                "Finds customers whose name or number contains the text, optionally only those with the given "
                        + "status. Returns at most " + READ_LIMIT + " rows: number, name, tier, status.",
                """
                        { "type": "object", "properties": {
                            "text": { "type": "string", "description": "Part of the name or number" },
                            "status": { "type": "string", "description": "Exact status to filter on" } } }""") {
            @Override
            public String execute(JsonNode args) {
                List<Customer> found = customers.fetch(0, READ_LIMIT, text(args, "text"), statusFilter(args), null)
                        .toList();
                return found.isEmpty() ? "No customers found."
                        : found.stream().map(CustomerAiTools::describe).collect(Collectors.joining("\n"));
            }
        };
    }

    private static AITool setStatus(CustomerService customers) {
        return new Tool("Customer_setStatus",
                "Changes the status of ONE customer, identified by its exact number (e.g. C-2026-0042). "
                        + "Allowed statuses: " + String.join(", ", STATUSES) + ".",
                """
                        { "type": "object", "properties": {
                            "number": { "type": "string" },
                            "status": { "type": "string", "enum": ["Active","Onboarding","Churn-risk","Paused"] } },
                          "required": ["number", "status"] }""") {
            @Override
            public boolean isWrite() {
                return true;
            }

            @Override
            public String getRequiredPermission() {
                return WRITE;
            }

            @Override
            public String describeAction(JsonNode args) {
                return "Set the status of customer " + text(args, "number") + " to " + text(args, "status");
            }

            @Override
            public String execute(JsonNode args) {
                String status = validStatus(args);
                Customer customer = customers.findByNumber(text(args, "number"))
                        .orElseThrow(() -> new ToolException("No customer with number " + text(args, "number")));
                customer.setStatus(status);
                customers.save(customer);
                return "Customer " + customer.getNumber() + " is now " + status + ".";
            }
        };
    }

    private static AITool setStatusBulk(CustomerService customers) {
        return new Tool("Customer_setStatusBulk",
                "Changes the status of every customer that currently has 'fromStatus' (and, optionally, whose name or "
                        + "number contains 'text') to 'toStatus'. Use for repetitive updates; at most " + BULK_LIMIT
                        + " customers per call.",
                """
                        { "type": "object", "properties": {
                            "fromStatus": { "type": "string" },
                            "toStatus": { "type": "string", "enum": ["Active","Onboarding","Churn-risk","Paused"] },
                            "text": { "type": "string", "description": "Optional part of the name or number" } },
                          "required": ["fromStatus", "toStatus"] }""") {
            @Override
            public boolean isWrite() {
                return true;
            }

            @Override
            public String getRequiredPermission() {
                return WRITE;
            }

            @Override
            public String describeAction(JsonNode args) {
                String text = text(args, "text");
                return "Set every customer with status " + text(args, "fromStatus")
                        + (text.isBlank() ? "" : " matching \"" + text + "\"") + " to " + text(args, "toStatus")
                        + " (up to " + BULK_LIMIT + " customers)";
            }

            @Override
            public String execute(JsonNode args) {
                String to = text(args, "toStatus");
                if (!STATUSES.contains(to)) {
                    throw new ToolException("Unknown status " + to + ". Allowed: " + STATUSES);
                }
                QueryFilter from = CustomerModel.STATUS.eq(text(args, "fromStatus"));
                List<Customer> matches = customers.fetch(0, BULK_LIMIT, text(args, "text"), from, null).toList();
                matches.forEach(c -> {
                    c.setStatus(to);
                    customers.save(c);
                });
                return "Updated " + matches.size() + " customer(s) to " + to + ": "
                        + matches.stream().map(Customer::getNumber).collect(Collectors.joining(", "));
            }
        };
    }

    private static String validStatus(JsonNode args) {
        String status = text(args, "status");
        if (!STATUSES.contains(status)) {
            throw new ToolException("Unknown status " + status + ". Allowed: " + STATUSES);
        }
        return status;
    }

    private static QueryFilter statusFilter(JsonNode args) {
        String status = text(args, "status");
        return status.isBlank() ? null : CustomerModel.STATUS.eq(status);
    }

    private static String describe(Customer c) {
        return c.getNumber() + " | " + c.getName() + " | " + c.getTier() + " | " + c.getStatus();
    }

    private static String text(JsonNode args, String field) {
        return args.path(field).asString("").trim();
    }

    private abstract static class Tool implements AITool {

        private final String name;
        private final String description;
        private final String schema;

        Tool(String name, String description, String schema) {
            this.name = name;
            this.description = description;
            this.schema = schema;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getDescription() {
            return description;
        }

        @Override
        public String getParametersSchema() {
            return schema;
        }
    }

}
