package com.holonplatform.vaadin.flow.ai.datastore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.vaadin.flow.component.ai.orchestrator.RequestListener;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.ai.provider.ToolException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class DatastoreAIControllerActionTest {

    private static final JsonNode ARGS = JsonMapper.builder().build().createObjectNode();

    private final AtomicInteger executed = new AtomicInteger();

    private AITool writeTool() {
        return new AITool() {
            public String getName() {
                return "Thing_update";
            }

            public String getDescription() {
                return "Updates a thing";
            }

            public String getParametersSchema() {
                return null;
            }

            public String execute(JsonNode arguments) {
                executed.incrementAndGet();
                return "done";
            }

            public boolean isWrite() {
                return true;
            }

            public String getRequiredPermission() {
                return "thing:write";
            }
        };
    }

    private LLMProvider.ToolSpec spec(Set<String> granted, ActionConfirmer confirmer) {
        DatastoreAIController controller = DatastoreAIController.builder().withTool(writeTool())
                .withPermissions(() -> granted::contains).withConfirmer(confirmer).build();
        controller.onRequest(mock(RequestListener.RequestEvent.class));
        return controller.getTools().get(0);
    }

    @Test
    void runsWhenPermittedAndConfirmed() {
        assertThat(spec(Set.of("thing:write"), d -> true).execute(ARGS)).isEqualTo("done");
        assertThat(executed).hasValue(1);
    }

    @Test
    void deniedWithoutPermissionAndNeverAsksOrRuns() {
        AtomicInteger asked = new AtomicInteger();
        LLMProvider.ToolSpec spec = spec(Set.of(), d -> {
            asked.incrementAndGet();
            return true;
        });
        assertThatThrownBy(() -> spec.execute(ARGS)).isInstanceOf(ToolException.class);
        assertThat(asked).hasValue(0);
        assertThat(executed).hasValue(0);
    }

    @Test
    void declinedByUserDoesNotRun() {
        LLMProvider.ToolSpec spec = spec(Set.of("thing:write"), d -> false);
        assertThatThrownBy(() -> spec.execute(ARGS)).isInstanceOf(ToolException.class);
        assertThat(executed).hasValue(0);
    }

    @Test
    void permissionsAreDeniedOutsideARequest() {
        DatastoreAIController controller = DatastoreAIController.builder().withTool(writeTool())
                .withPermissions(() -> p -> true).withConfirmer(d -> true).build();
        assertThatThrownBy(() -> controller.getTools().get(0).execute(ARGS)).isInstanceOf(ToolException.class);
    }

    @Test
    void writeToolWithoutConfirmerOrPermissionFailsToBuild() {
        assertThatThrownBy(() -> DatastoreAIController.builder().withTool(writeTool())
                .withPermissions(() -> p -> true).build()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> DatastoreAIController.builder().withTool(writeTool()).withConfirmer(d -> true)
                .build()).isInstanceOf(IllegalStateException.class);
    }

}
