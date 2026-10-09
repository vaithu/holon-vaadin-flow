/*
 * Copyright 2026 IyenSoft.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.iyensoft.vaadin.flow.bpmn;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BpmnValidatorTest {

    private final BpmnValidator validator = new BpmnValidator();

    // =========================================================================
    // Fixtures
    // =========================================================================

    /** Wraps process content in a definitions element. */
    private static String doc(String processBody) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                                  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                                  xmlns:flowable="http://flowable.org/bpmn"
                                  id="Definitions_1" targetNamespace="http://iyensoft.com/bpmn">
                  %s
                  <bpmndi:BPMNDiagram id="D_1"/>
                </bpmn:definitions>
                """.formatted(processBody);
    }

    private static List<String> rules(List<BpmnValidationIssue> issues) {
        return issues.stream().map(BpmnValidationIssue::rule).toList();
    }

    private static List<String> errorRules(List<BpmnValidationIssue> issues) {
        return issues.stream().filter(BpmnValidationIssue::isError)
                .map(BpmnValidationIssue::rule).toList();
    }

    // =========================================================================

    @Nested
    @DisplayName("document level")
    class DocumentLevel {

        @Test
        void reportsEmptyInput() {
            assertThat(rules(validator.validate(null))).containsExactly("document.empty");
            assertThat(rules(validator.validate("   "))).containsExactly("document.empty");
        }

        @Test
        void reportsMalformedXml() {
            assertThat(rules(validator.validate("<definitions><unclosed>")))
                    .containsExactly("document.malformed");
        }

        @Test
        void reportsNonBpmnXml() {
            assertThat(rules(validator.validate("<html><body>nope</body></html>")))
                    .containsExactly("document.not-bpmn");
        }

        @Test
        void reportsDocumentWithoutProcess() {
            assertThat(rules(validator.validate(doc(""))))
                    .contains("document.no-process");
        }

        @Test
        void warnsWhenThereIsNoDiagramInterchange() {
            String xml = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL">
                      <bpmn:process id="p" isExecutable="false">
                        <bpmn:startEvent id="s"><bpmn:outgoing>f</bpmn:outgoing></bpmn:startEvent>
                        <bpmn:endEvent id="e"><bpmn:incoming>f</bpmn:incoming></bpmn:endEvent>
                        <bpmn:sequenceFlow id="f" sourceRef="s" targetRef="e"/>
                      </bpmn:process>
                    </bpmn:definitions>
                    """;
            assertThat(rules(validator.validate(xml))).contains("diagram.no-di");
        }

        @Test
        void isHardenedAgainstXxe() {
            // A classic external-entity payload. The parser must refuse the doctype outright
            // rather than resolving the entity.
            String xml = """
                    <?xml version="1.0"?>
                    <!DOCTYPE definitions [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                    <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL">
                      <process id="&xxe;" isExecutable="true"/>
                    </definitions>
                    """;

            List<BpmnValidationIssue> issues = validator.validate(xml);

            assertThat(rules(issues)).containsExactly("document.malformed");
            assertThat(issues).allSatisfy(issue ->
                    assertThat(issue.message()).doesNotContain("root:"));
        }
    }

    @Nested
    @DisplayName("descriptive diagrams (isExecutable=false)")
    class DescriptiveDiagrams {

        /**
         * The rule that motivated this validator. A specification diagram labels the flows out of
         * a gateway instead of giving them conditions, and names no assignees. All of that is
         * correct, and must not be reported.
         */
        @Test
        void doesNotApplyExecutableRules() {
            String xml = doc("""
                    <bpmn:process id="spec" name="Spec" isExecutable="false">
                      <bpmn:startEvent id="s"><bpmn:outgoing>f1</bpmn:outgoing></bpmn:startEvent>
                      <bpmn:userTask id="t" name="UC-004 Find Owners">
                        <bpmn:incoming>f1</bpmn:incoming><bpmn:outgoing>f2</bpmn:outgoing>
                      </bpmn:userTask>
                      <bpmn:exclusiveGateway id="g" name="What changed?">
                        <bpmn:incoming>f2</bpmn:incoming>
                        <bpmn:outgoing>fa</bpmn:outgoing><bpmn:outgoing>fb</bpmn:outgoing>
                      </bpmn:exclusiveGateway>
                      <bpmn:userTask id="a" name="UC-006 Update Owner">
                        <bpmn:incoming>fa</bpmn:incoming><bpmn:outgoing>f3</bpmn:outgoing>
                      </bpmn:userTask>
                      <bpmn:userTask id="b" name="UC-008 Update Pet">
                        <bpmn:incoming>fb</bpmn:incoming><bpmn:outgoing>f4</bpmn:outgoing>
                      </bpmn:userTask>
                      <bpmn:endEvent id="e">
                        <bpmn:incoming>f3</bpmn:incoming><bpmn:incoming>f4</bpmn:incoming>
                      </bpmn:endEvent>
                      <bpmn:sequenceFlow id="f1" sourceRef="s" targetRef="t"/>
                      <bpmn:sequenceFlow id="f2" sourceRef="t" targetRef="g"/>
                      <bpmn:sequenceFlow id="fa" name="owner details" sourceRef="g" targetRef="a"/>
                      <bpmn:sequenceFlow id="fb" name="pet details" sourceRef="g" targetRef="b"/>
                      <bpmn:sequenceFlow id="f3" sourceRef="a" targetRef="e"/>
                      <bpmn:sequenceFlow id="f4" sourceRef="b" targetRef="e"/>
                    </bpmn:process>
                    """);

            List<BpmnValidationIssue> issues = validator.validate(xml);

            assertThat(issues)
                    .as("a valid specification diagram must produce no findings at all")
                    .isEmpty();
        }

        @Test
        void stillAppliesStructuralRules() {
            // A dangling reference is wrong in any document, executable or not.
            String xml = doc("""
                    <bpmn:process id="spec" isExecutable="false">
                      <bpmn:startEvent id="s"><bpmn:outgoing>f1</bpmn:outgoing></bpmn:startEvent>
                      <bpmn:endEvent id="e"><bpmn:incoming>f1</bpmn:incoming></bpmn:endEvent>
                      <bpmn:sequenceFlow id="f1" sourceRef="s" targetRef="ghost"/>
                    </bpmn:process>
                    """);

            assertThat(errorRules(validator.validate(xml))).contains("flow.dangling-target");
        }
    }

    @Nested
    @DisplayName("executable processes")
    class ExecutableProcesses {

        private static final String VALID = """
                <bpmn:process id="orderApproval" name="Order Approval" isExecutable="true">
                  <bpmn:startEvent id="s"><bpmn:outgoing>f1</bpmn:outgoing></bpmn:startEvent>
                  <bpmn:userTask id="t" name="Approve" flowable:candidateGroups="managers">
                    <bpmn:incoming>f1</bpmn:incoming><bpmn:outgoing>f2</bpmn:outgoing>
                  </bpmn:userTask>
                  <bpmn:exclusiveGateway id="g" name="Approved?" default="fb">
                    <bpmn:incoming>f2</bpmn:incoming>
                    <bpmn:outgoing>fa</bpmn:outgoing><bpmn:outgoing>fb</bpmn:outgoing>
                  </bpmn:exclusiveGateway>
                  <bpmn:serviceTask id="ship" name="Ship" flowable:delegateExpression="${shipper}">
                    <bpmn:incoming>fa</bpmn:incoming><bpmn:outgoing>f3</bpmn:outgoing>
                  </bpmn:serviceTask>
                  <bpmn:endEvent id="e">
                    <bpmn:incoming>f3</bpmn:incoming><bpmn:incoming>fb</bpmn:incoming>
                  </bpmn:endEvent>
                  <bpmn:sequenceFlow id="f1" sourceRef="s" targetRef="t"/>
                  <bpmn:sequenceFlow id="f2" sourceRef="t" targetRef="g"/>
                  <bpmn:sequenceFlow id="fa" sourceRef="g" targetRef="ship">
                    <bpmn:conditionExpression>${approved}</bpmn:conditionExpression>
                  </bpmn:sequenceFlow>
                  <bpmn:sequenceFlow id="fb" sourceRef="g" targetRef="e"/>
                  <bpmn:sequenceFlow id="f3" sourceRef="ship" targetRef="e"/>
                </bpmn:process>
                """;

        @Test
        void acceptsAWellFormedExecutableProcess() {
            assertThat(validator.validate(doc(VALID))).isEmpty();
            assertThat(validator.isDeployable(doc(VALID))).isTrue();
        }

        @Test
        void reportsGatewayFlowWithNeitherConditionNorDefault() {
            String xml = doc(VALID.replace(" default=\"fb\"", ""));

            List<BpmnValidationIssue> issues = validator.validate(xml);

            assertThat(errorRules(issues)).contains("gateway.missing-condition");
            assertThat(rules(issues)).contains("gateway.no-default");
            assertThat(validator.isDeployable(xml)).isFalse();
        }

        @Test
        void reportsUserTaskNobodyCanClaim() {
            String xml = doc(VALID.replace(" flowable:candidateGroups=\"managers\"", ""));

            assertThat(rules(validator.validate(xml))).contains("user-task.no-assignee");
        }

        @Test
        void reportsServiceTaskThatDoesNothing() {
            String xml = doc(VALID.replace(" flowable:delegateExpression=\"${shipper}\"", ""));

            assertThat(rules(validator.validate(xml)))
                    .contains("service-task.no-implementation");
        }

        @Test
        void reportsMissingStartEvent() {
            String xml = doc("""
                    <bpmn:process id="p" name="P" isExecutable="true">
                      <bpmn:endEvent id="e"/>
                    </bpmn:process>
                    """);

            assertThat(errorRules(validator.validate(xml))).contains("process.no-start-event");
        }

        @Test
        void warnsAboutUnreachableAndDeadEndNodes() {
            String xml = doc("""
                    <bpmn:process id="p" name="P" isExecutable="true">
                      <bpmn:startEvent id="s"><bpmn:outgoing>f1</bpmn:outgoing></bpmn:startEvent>
                      <bpmn:userTask id="orphan" name="Orphan" flowable:assignee="kim"/>
                      <bpmn:endEvent id="e"><bpmn:incoming>f1</bpmn:incoming></bpmn:endEvent>
                      <bpmn:sequenceFlow id="f1" sourceRef="s" targetRef="e"/>
                    </bpmn:process>
                    """);

            List<BpmnValidationIssue> issues = validator.validate(xml);

            assertThat(rules(issues)).contains("node.no-incoming", "node.no-outgoing");
            assertThat(issues).anySatisfy(issue ->
                    assertThat(issue.elementId()).isEqualTo("orphan"));
        }

        @Test
        void reportsDelegateClassesFromAnotherEngine() {
            String xml = doc("""
                    <bpmn:process id="p" name="P" isExecutable="true">
                      <bpmn:startEvent id="s"><bpmn:outgoing>f1</bpmn:outgoing></bpmn:startEvent>
                      <bpmn:serviceTask id="svc" name="Go"
                                        flowable:class="org.activiti.engine.MyDelegate">
                        <bpmn:incoming>f1</bpmn:incoming><bpmn:outgoing>f2</bpmn:outgoing>
                      </bpmn:serviceTask>
                      <bpmn:endEvent id="e"><bpmn:incoming>f2</bpmn:incoming></bpmn:endEvent>
                      <bpmn:sequenceFlow id="f1" sourceRef="s" targetRef="svc"/>
                      <bpmn:sequenceFlow id="f2" sourceRef="svc" targetRef="e"/>
                    </bpmn:process>
                    """);

            assertThat(errorRules(validator.validate(xml))).contains("engine.foreign-class");
        }
    }

    @Nested
    @DisplayName("timers")
    class Timers {

        private static String withTimer(String duration, String cancelActivity) {
            return doc("""
                    <bpmn:process id="p" name="P" isExecutable="true">
                      <bpmn:startEvent id="s"><bpmn:outgoing>f1</bpmn:outgoing></bpmn:startEvent>
                      <bpmn:userTask id="t" name="Wait" flowable:assignee="kim">
                        <bpmn:incoming>f1</bpmn:incoming><bpmn:outgoing>f2</bpmn:outgoing>
                      </bpmn:userTask>
                      <bpmn:boundaryEvent id="timer" attachedToRef="t"%s>
                        <bpmn:outgoing>f3</bpmn:outgoing>
                        <bpmn:timerEventDefinition>
                          <bpmn:timeDuration>%s</bpmn:timeDuration>
                        </bpmn:timerEventDefinition>
                      </bpmn:boundaryEvent>
                      <bpmn:endEvent id="e">
                        <bpmn:incoming>f2</bpmn:incoming><bpmn:incoming>f3</bpmn:incoming>
                      </bpmn:endEvent>
                      <bpmn:sequenceFlow id="f1" sourceRef="s" targetRef="t"/>
                      <bpmn:sequenceFlow id="f2" sourceRef="t" targetRef="e"/>
                      <bpmn:sequenceFlow id="f3" sourceRef="timer" targetRef="e"/>
                    </bpmn:process>
                    """.formatted(cancelActivity, duration));
        }

        @Test
        void acceptsIso8601Durations() {
            assertThat(rules(validator.validate(withTimer("PT30M", " cancelActivity=\"true\""))))
                    .doesNotContain("timer.invalid-duration");
            assertThat(rules(validator.validate(withTimer("P1DT2H", " cancelActivity=\"true\""))))
                    .doesNotContain("timer.invalid-duration");
            assertThat(rules(validator.validate(withTimer("P1M", " cancelActivity=\"true\""))))
                    .doesNotContain("timer.invalid-duration");
        }

        @Test
        void rejectsNonIso8601Durations() {
            assertThat(errorRules(validator.validate(withTimer("30 minutes", " cancelActivity=\"true\""))))
                    .contains("timer.invalid-duration");
        }

        @Test
        void doesNotJudgeRuntimeExpressions() {
            assertThat(rules(validator.validate(withTimer("${slaDuration}", " cancelActivity=\"true\""))))
                    .doesNotContain("timer.invalid-duration");
        }

        @Test
        void warnsWhenCancelActivityIsUnstated() {
            assertThat(rules(validator.validate(withTimer("PT30M", ""))))
                    .contains("timer.cancel-activity-unset");
        }
    }

    @Nested
    @DisplayName("supported element types")
    class SupportedTypes {

        @Test
        void enforcesTheRestrictedSubsetTheUiOnlySuggests() {
            String xml = doc("""
                    <bpmn:process id="p" name="P" isExecutable="true">
                      <bpmn:startEvent id="s"><bpmn:outgoing>f1</bpmn:outgoing></bpmn:startEvent>
                      <bpmn:parallelGateway id="pg">
                        <bpmn:incoming>f1</bpmn:incoming><bpmn:outgoing>f2</bpmn:outgoing>
                      </bpmn:parallelGateway>
                      <bpmn:endEvent id="e"><bpmn:incoming>f2</bpmn:incoming></bpmn:endEvent>
                      <bpmn:sequenceFlow id="f1" sourceRef="s" targetRef="pg"/>
                      <bpmn:sequenceFlow id="f2" sourceRef="pg" targetRef="e"/>
                    </bpmn:process>
                    """);

            var restricted = validator.withSupportedTypes(
                    Set.of("startEvent", "endEvent", "userTask", "serviceTask",
                           "exclusiveGateway", "sequenceFlow"));

            assertThat(errorRules(restricted.validate(xml)))
                    .contains("element.unsupported-type");
            // the default validator allows anything
            assertThat(rules(validator.validate(xml)))
                    .doesNotContain("element.unsupported-type");
        }

        @Test
        void configurationMethodsDoNotMutateTheReceiver() {
            var restricted = validator.withSupportedTypes(Set.of("startEvent"));

            assertThat(restricted).isNotSameAs(validator);
            assertThat(rules(validator.validate(doc(ExecutableProcesses.VALID))))
                    .doesNotContain("element.unsupported-type");
        }
    }

    @Nested
    @DisplayName("issue rendering")
    class IssueRendering {

        @Test
        void describesItselfForLogs() {
            var issue = BpmnValidationIssue.error("Activity_1", "some.rule", "Something is wrong.");

            assertThat(issue.describe())
                    .isEqualTo("ERROR [Activity_1] some.rule: Something is wrong.");
        }

        @Test
        void omitsTheElementWhenTheIssueIsDocumentWide() {
            var issue = BpmnValidationIssue.error("", "document.empty", "Empty.");

            assertThat(issue.describe()).isEqualTo("ERROR document.empty: Empty.");
        }
    }
}

