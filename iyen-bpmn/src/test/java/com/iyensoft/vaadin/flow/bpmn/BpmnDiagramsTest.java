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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BpmnDiagramsTest {

    @Nested
    @DisplayName("emptyDiagram")
    class EmptyDiagram {

        @Test
        void producesUsableBpmn() {
            String xml = BpmnDiagrams.emptyDiagram();

            assertThat(BpmnDiagrams.looksLikeBpmn(xml)).isTrue();
            assertThat(BpmnDiagrams.readProcessId(xml)).isEqualTo(BpmnDiagrams.DEFAULT_PROCESS_ID);
        }

        @Test
        void isExecutableAndCarriesDiagramInterchange() {
            String xml = BpmnDiagrams.emptyDiagram();

            // Without BPMNDI the diagram imports but renders nothing.
            assertThat(xml)
                    .contains("isExecutable=\"true\"")
                    .contains("BPMNDiagram")
                    .contains("BPMNShape")
                    .contains("dc:Bounds");
        }

        @Test
        void usesTheGivenProcessId() {
            String xml = BpmnDiagrams.emptyDiagram("orderApproval");

            assertThat(BpmnDiagrams.readProcessId(xml)).isEqualTo("orderApproval");
            // the DI plane must reference the same process, or nothing renders
            assertThat(xml).contains("bpmnElement=\"orderApproval\"");
        }

        @Test
        void rejectsIdsThatWouldBreakTheXml() {
            assertThatThrownBy(() -> BpmnDiagrams.emptyDiagram("bad\" id"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("NCName");

            assertThatThrownBy(() -> BpmnDiagrams.emptyDiagram("1starts-with-digit"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsMissingId() {
            assertThatThrownBy(() -> BpmnDiagrams.emptyDiagram(null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> BpmnDiagrams.emptyDiagram("  "))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("looksLikeBpmn")
    class LooksLikeBpmn {

        @Test
        void acceptsPrefixedAndUnprefixedDefinitions() {
            assertThat(BpmnDiagrams.looksLikeBpmn("<bpmn:definitions/>")).isTrue();
            assertThat(BpmnDiagrams.looksLikeBpmn("<definitions/>")).isTrue();
        }

        @Test
        void rejectsThingsThatAreNotDiagrams() {
            assertThat(BpmnDiagrams.looksLikeBpmn(null)).isFalse();
            assertThat(BpmnDiagrams.looksLikeBpmn("")).isFalse();
            assertThat(BpmnDiagrams.looksLikeBpmn("   ")).isFalse();
            assertThat(BpmnDiagrams.looksLikeBpmn("<html><body>404</body></html>")).isFalse();
        }
    }

    @Nested
    @DisplayName("readProcessId")
    class ReadProcessId {

        @Test
        void readsThroughACollaborationWrapper() {
            // Specification diagrams wrap the process in a collaboration and point the DI plane at
            // the collaboration, not the process. The process id must still be found.
            String xml = """
                    <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL">
                      <bpmn:collaboration id="Collaboration_1">
                        <bpmn:participant id="Participant_1" processRef="Process_Orders"/>
                      </bpmn:collaboration>
                      <bpmn:process id="Process_Orders" isExecutable="false"/>
                    </bpmn:definitions>
                    """;

            assertThat(BpmnDiagrams.readProcessId(xml)).isEqualTo("Process_Orders");
        }

        @Test
        void returnsNullWhenThereIsNoProcess() {
            assertThat(BpmnDiagrams.readProcessId("<bpmn:definitions/>")).isNull();
            assertThat(BpmnDiagrams.readProcessId(null)).isNull();
        }
    }

    @Nested
    @DisplayName("orEmpty")
    class OrEmpty {

        @Test
        void passesValidDiagramsThrough() {
            String xml = BpmnDiagrams.emptyDiagram("keepMe");
            assertThat(BpmnDiagrams.orEmpty(xml)).isSameAs(xml);
        }

        @Test
        void substitutesAnEmptyDiagramForUnusableInput() {
            assertThat(BpmnDiagrams.readProcessId(BpmnDiagrams.orEmpty(null)))
                    .isEqualTo(BpmnDiagrams.DEFAULT_PROCESS_ID);
            assertThat(BpmnDiagrams.readProcessId(BpmnDiagrams.orEmpty("  ")))
                    .isEqualTo(BpmnDiagrams.DEFAULT_PROCESS_ID);
            assertThat(BpmnDiagrams.readProcessId(BpmnDiagrams.orEmpty("not xml at all")))
                    .isEqualTo(BpmnDiagrams.DEFAULT_PROCESS_ID);
        }
    }
}

