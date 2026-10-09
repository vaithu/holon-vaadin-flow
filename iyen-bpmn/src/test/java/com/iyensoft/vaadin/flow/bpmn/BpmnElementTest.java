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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BpmnElementTest {

    @Test
    void stripsTheNamespacePrefixFromTheType() {
        var element = new BpmnElement("Activity_1", "bpmn:UserTask", "Approve", "");

        assertThat(element.simpleType()).isEqualTo("UserTask");
    }

    @Test
    void matchesTypesWithOrWithoutPrefix() {
        var element = new BpmnElement("Activity_1", "bpmn:UserTask", "Approve", "");

        assertThat(element.isType("UserTask")).isTrue();
        assertThat(element.isType("bpmn:UserTask")).isTrue();
        assertThat(element.isType("usertask")).isTrue();
        assertThat(element.isType("ServiceTask")).isFalse();
        assertThat(element.isType(null)).isFalse();
    }

    @Test
    void classifiesTheCommonShapes() {
        assertThat(new BpmnElement("a", "bpmn:UserTask", "", "").isUserTask()).isTrue();
        assertThat(new BpmnElement("a", "bpmn:ServiceTask", "", "").isServiceTask()).isTrue();
        assertThat(new BpmnElement("a", "bpmn:ScriptTask", "", "").isTask()).isTrue();
        assertThat(new BpmnElement("a", "bpmn:ExclusiveGateway", "", "").isGateway()).isTrue();
        assertThat(new BpmnElement("a", "bpmn:StartEvent", "", "").isEvent()).isTrue();
        assertThat(new BpmnElement("a", "bpmn:SequenceFlow", "", "").isSequenceFlow()).isTrue();

        assertThat(new BpmnElement("a", "bpmn:StartEvent", "", "").isTask()).isFalse();
    }

    @Test
    void extractsTheUseCaseIdFromTheName() {
        var element = new BpmnElement("Activity_1", "bpmn:UserTask",
                "UC-004 Find Owners by Last Name", "");

        assertThat(element.useCaseId()).contains("UC-004");
    }

    @Test
    void hasNoUseCaseIdWhenTheNameDoesNotStartWithOne() {
        assertThat(new BpmnElement("a", "bpmn:UserTask", "Approve order", "").useCaseId())
                .isEmpty();
        // must be a leading token, not merely present somewhere
        assertThat(new BpmnElement("a", "bpmn:UserTask", "see UC-004 for detail", "").useCaseId())
                .isEmpty();
        assertThat(new BpmnElement("a", "bpmn:UserTask", "", "").useCaseId()).isEmpty();
    }

    @Test
    void normalisesNullNameAndDocumentationToEmpty() {
        var element = new BpmnElement("Activity_1", "bpmn:Task", null, null);

        assertThat(element.name()).isEmpty();
        assertThat(element.documentation()).isEmpty();
    }

    @Test
    void fallsBackToTypeAndIdWhenUnnamed() {
        assertThat(new BpmnElement("Activity_1", "bpmn:UserTask", "", "").displayLabel())
                .isEqualTo("UserTask (Activity_1)");
        assertThat(new BpmnElement("Activity_1", "bpmn:UserTask", "Approve", "").displayLabel())
                .isEqualTo("Approve");
    }

    @Test
    void rejectsAnElementWithoutIdentityBecauseItCannotBeAddressed() {
        assertThatThrownBy(() -> new BpmnElement(null, "bpmn:Task", "", ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BpmnElement("  ", "bpmn:Task", "", ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BpmnElement("Activity_1", null, "", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

