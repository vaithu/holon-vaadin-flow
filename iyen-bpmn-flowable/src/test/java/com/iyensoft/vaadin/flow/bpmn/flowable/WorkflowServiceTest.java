package com.iyensoft.vaadin.flow.bpmn.flowable;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs a real engine on H2: deploy a diagram, start it, work the inbox, read the state back.
 * This is the contract the Vaadin views rely on.
 */
@SpringBootTest(classes = WorkflowServiceTest.TestApp.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:bpmnflowable;DB_CLOSE_DELAY=-1",
        "flowable.async-executor-activate=false"
})
class WorkflowServiceTest {

    @Configuration
    @EnableAutoConfiguration
    static class TestApp {
    }

    private static final String REVIEW = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                         xmlns:flowable="http://flowable.org/bpmn"
                         targetNamespace="http://iyensoft.com/test">
              <process id="review" name="Review" isExecutable="true">
                <startEvent id="start"/>
                <userTask id="Activity_Review" name="Review" flowable:candidateGroups="REVIEWER"/>
                <endEvent id="end"/>
                <sequenceFlow id="f1" sourceRef="start" targetRef="Activity_Review"/>
                <sequenceFlow id="f2" sourceRef="Activity_Review" targetRef="end"/>
              </process>
            </definitions>
            """;

    /** A gateway whose branches have neither conditions nor a default: a validation error. */
    private static final String BROKEN = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                         targetNamespace="http://iyensoft.com/test">
              <process id="broken" name="Broken" isExecutable="true">
                <startEvent id="start"/>
                <exclusiveGateway id="gw"/>
                <endEvent id="a"/>
                <endEvent id="b"/>
                <sequenceFlow id="f1" sourceRef="start" targetRef="gw"/>
                <sequenceFlow id="f2" sourceRef="gw" targetRef="a"/>
                <sequenceFlow id="f3" sourceRef="gw" targetRef="b"/>
              </process>
            </definitions>
            """;

    @Autowired
    BpmnDeployer deployer;
    @Autowired
    WorkflowService workflow;

    @Test
    void deployingTheSameDiagramTwiceDoesNotMintANewVersion() {
        DeployedProcess first = deployer.deploy(REVIEW, "Review");
        DeployedProcess second = deployer.deploy(REVIEW, "Review");

        assertThat(first.key()).isEqualTo("review");
        assertThat(second.version()).isEqualTo(first.version());
        assertThat(deployer.latestXml("review")).isPresent();
    }

    @Test
    void aDiagramWithValidationErrorsIsRefusedBeforeItReachesTheEngine() {
        assertThatThrownBy(() -> deployer.deploy(BROKEN, "Broken"))
                .isInstanceOf(BpmnDeploymentException.class)
                .satisfies(ex -> assertThat(((BpmnDeploymentException) ex).getIssues())
                        .anyMatch(i -> i.isError() && i.rule().equals("gateway.missing-condition")));
        assertThat(deployer.latestXml("broken")).isEmpty();
    }

    @Test
    void theInboxIsPerGroupAndOnlyAMemberCanComplete() {
        deployer.deploy(REVIEW, "Review");
        workflow.start("review", "DOC-1", "alice", Map.of("amount", 10d));

        List<String> reviewer = List.of("REVIEWER");
        List<String> other = List.of("SALES");

        assertThat(workflow.inbox("bob", reviewer)).extracting(TaskInfo::businessKey).contains("DOC-1");
        assertThat(workflow.inbox("alice", other)).extracting(TaskInfo::businessKey).doesNotContain("DOC-1");

        TaskInfo task = workflow.inbox("bob", reviewer).stream()
                .filter(t -> "DOC-1".equals(t.businessKey())).findFirst().orElseThrow();

        assertThatThrownBy(() -> workflow.complete(task.taskId(), "alice", other, Map.of(), null))
                .isInstanceOf(SecurityException.class);

        ActivityState waiting = workflow.activityState("review", "DOC-1").orElseThrow();
        assertThat(waiting.finished()).isFalse();
        assertThat(waiting.active()).containsExactly("Activity_Review");

        workflow.complete(task.taskId(), "bob", reviewer, Map.of(), "looks fine");

        ActivityState done = workflow.activityState("review", "DOC-1").orElseThrow();
        assertThat(done.finished()).isTrue();
        assertThat(done.active()).isEmpty();
        assertThat(done.completed()).contains("start", "Activity_Review", "end");
    }

    @Test
    void aCompletedTaskLeavesEveryonesInbox() {
        deployer.deploy(REVIEW, "Review");
        workflow.start("review", "DOC-2", "alice", Map.of());
        List<String> reviewer = List.of("REVIEWER");

        TaskInfo task = workflow.inbox("bob", reviewer).stream()
                .filter(t -> "DOC-2".equals(t.businessKey())).findFirst().orElseThrow();
        workflow.complete(task.taskId(), "bob", reviewer, Map.of(), null);

        assertThat(workflow.inbox("carol", reviewer)).extracting(TaskInfo::businessKey).doesNotContain("DOC-2");
    }

    @Test
    void blankArgumentsAreRejectedUpFront() {
        assertThatThrownBy(() -> workflow.start("review", " ", "alice", Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> workflow.inbox(null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> deployer.deploy(" ", "x"))
                .isInstanceOf(BpmnDeploymentException.class);
    }

    @Test
    void inboxReturnsProcessVariablesAndHonoursTheCap() {
        deployer.deploy(REVIEW, "Review");
        workflow.start("review", "DOC-3", "alice", Map.of("amount", 42d));
        workflow.start("review", "DOC-4", "alice", Map.of("amount", 7d));

        List<TaskInfo> capped = workflow.inbox("bob", List.of("REVIEWER"), 1);
        assertThat(capped).hasSize(1);
        assertThat(capped.get(0).variables()).containsKey("amount");
    }
}
