package com.holonplatform.vaadin.flow.demo.ui.views;

/**
 * BPMN 2.0 documents used by {@link BpmnDemoView}.
 *
 * <p>Two diagrams, deliberately of different kinds:
 * <ul>
 *   <li>{@link #ORDER_APPROVAL} – an <em>executable</em> process ({@code isExecutable="true"})
 *       with the {@code flowable:} namespace, gateway conditions and a default flow. This is what a
 *       process engine would deploy.</li>
 *   <li>{@link #CUSTOMER_ONBOARDING} – a <em>specification</em> diagram
 *       ({@code isExecutable="false"}) with a pool and lane and no engine namespace at all. This is
 *       documentation: it shows how use cases fit together and needs no engine to be useful.</li>
 * </ul>
 *
 * <p>Both carry complete BPMN diagram interchange ({@code BPMNShape} / {@code BPMNEdge}); without
 * it a document imports successfully but renders as a blank canvas.
 */
final class SampleDiagrams {

    private SampleDiagrams() {
    }

    /**
     * An executable order-approval process.
     *
     * <p>Note the gateway: {@code Flow_Approved} carries a {@code conditionExpression} and
     * {@code Flow_Rejected} is declared as the gateway's {@code default}. In an executable process
     * every outgoing flow but one needs a condition, or the engine's routing is undefined.
     */
    static final String ORDER_APPROVAL = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
                              xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                              xmlns:flowable="http://flowable.org/bpmn"
                              id="Definitions_OrderApproval"
                              targetNamespace="http://iyensoft.com/bpmn">
              <bpmn:process id="orderApproval" name="Order Approval" isExecutable="true">
                <bpmn:documentation>A customer order is received, reviewed by a manager, and either shipped or rejected.</bpmn:documentation>
                <bpmn:startEvent id="StartEvent_1" name="Order received">
                  <bpmn:outgoing>Flow_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:userTask id="Activity_Receive" name="Record order" flowable:assignee="${initiator}">
                  <bpmn:incoming>Flow_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:userTask id="Activity_Approve" name="Approve order" flowable:candidateGroups="managers">
                  <bpmn:incoming>Flow_2</bpmn:incoming>
                  <bpmn:outgoing>Flow_3</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:exclusiveGateway id="Gateway_Approved" name="Approved?" default="Flow_Rejected">
                  <bpmn:incoming>Flow_3</bpmn:incoming>
                  <bpmn:outgoing>Flow_Approved</bpmn:outgoing>
                  <bpmn:outgoing>Flow_Rejected</bpmn:outgoing>
                </bpmn:exclusiveGateway>
                <bpmn:serviceTask id="Activity_Ship" name="Ship order" flowable:delegateExpression="${shippingService}">
                  <bpmn:incoming>Flow_Approved</bpmn:incoming>
                  <bpmn:outgoing>Flow_4</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:endEvent id="EndEvent_Done" name="Order shipped">
                  <bpmn:incoming>Flow_4</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:endEvent id="EndEvent_Rejected" name="Order rejected">
                  <bpmn:incoming>Flow_Rejected</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_1" sourceRef="StartEvent_1" targetRef="Activity_Receive"/>
                <bpmn:sequenceFlow id="Flow_2" sourceRef="Activity_Receive" targetRef="Activity_Approve"/>
                <bpmn:sequenceFlow id="Flow_3" sourceRef="Activity_Approve" targetRef="Gateway_Approved"/>
                <bpmn:sequenceFlow id="Flow_Approved" name="approved" sourceRef="Gateway_Approved" targetRef="Activity_Ship">
                  <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression">${approved}</bpmn:conditionExpression>
                </bpmn:sequenceFlow>
                <bpmn:sequenceFlow id="Flow_Rejected" name="rejected" sourceRef="Gateway_Approved" targetRef="EndEvent_Rejected"/>
                <bpmn:sequenceFlow id="Flow_4" sourceRef="Activity_Ship" targetRef="EndEvent_Done"/>
              </bpmn:process>
              <bpmndi:BPMNDiagram id="BPMNDiagram_1">
                <bpmndi:BPMNPlane id="BPMNPlane_1" bpmnElement="orderApproval">
                  <bpmndi:BPMNShape id="StartEvent_1_di" bpmnElement="StartEvent_1">
                    <dc:Bounds x="160" y="180" width="36" height="36"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="140" y="223" width="78" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_Receive_di" bpmnElement="Activity_Receive">
                    <dc:Bounds x="240" y="158" width="100" height="80"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_Approve_di" bpmnElement="Activity_Approve">
                    <dc:Bounds x="390" y="158" width="100" height="80"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Gateway_Approved_di" bpmnElement="Gateway_Approved" isMarkerVisible="true">
                    <dc:Bounds x="540" y="173" width="50" height="50"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="536" y="143" width="59" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_Ship_di" bpmnElement="Activity_Ship">
                    <dc:Bounds x="640" y="158" width="100" height="80"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="EndEvent_Done_di" bpmnElement="EndEvent_Done">
                    <dc:Bounds x="800" y="180" width="36" height="36"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="778" y="223" width="80" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="EndEvent_Rejected_di" bpmnElement="EndEvent_Rejected">
                    <dc:Bounds x="640" y="302" width="36" height="36"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="616" y="345" width="84" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="Flow_1_di" bpmnElement="Flow_1">
                    <di:waypoint x="196" y="198"/>
                    <di:waypoint x="240" y="198"/>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_2_di" bpmnElement="Flow_2">
                    <di:waypoint x="340" y="198"/>
                    <di:waypoint x="390" y="198"/>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_3_di" bpmnElement="Flow_3">
                    <di:waypoint x="490" y="198"/>
                    <di:waypoint x="540" y="198"/>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_Approved_di" bpmnElement="Flow_Approved">
                    <di:waypoint x="590" y="198"/>
                    <di:waypoint x="640" y="198"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="593" y="180" width="47" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_Rejected_di" bpmnElement="Flow_Rejected">
                    <di:waypoint x="565" y="223"/>
                    <di:waypoint x="565" y="320"/>
                    <di:waypoint x="640" y="320"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="570" y="296" width="44" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_4_di" bpmnElement="Flow_4">
                    <di:waypoint x="740" y="198"/>
                    <di:waypoint x="800" y="198"/>
                  </bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    /**
     * A specification diagram for customer onboarding.
     *
     * <p>{@code isExecutable="false"}, no engine namespace, and the flows out of the gateway carry
     * labels rather than condition expressions — perfectly valid, because nothing executes this.
     * A validator must therefore gate its executable-process rules on {@code isExecutable="true"},
     * or it would reject documents like this one.
     *
     * <p>The user tasks are named after the use cases they realise, so
     * {@code BpmnElement.useCaseId()} can link each shape back to its specification.
     */
    static final String CUSTOMER_ONBOARDING = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
                              id="Definitions_CustomerOnboarding"
                              targetNamespace="http://iyensoft.com/bpmn">
              <bpmn:collaboration id="Collaboration_CustomerOnboarding">
                <bpmn:participant id="Participant_BackOffice" name="Back Office" processRef="customerOnboarding"/>
              </bpmn:collaboration>
              <bpmn:process id="customerOnboarding" name="Customer Onboarding" isExecutable="false">
                <bpmn:documentation>A prospective customer applies for an account. The back office captures their details, verifies their identity, and either opens the account or records the rejection.</bpmn:documentation>
                <bpmn:laneSet id="LaneSet_1">
                  <bpmn:lane id="Lane_Clerk" name="Onboarding Clerk">
                    <bpmn:flowNodeRef>StartEvent_Applied</bpmn:flowNodeRef>
                    <bpmn:flowNodeRef>Activity_Capture</bpmn:flowNodeRef>
                    <bpmn:flowNodeRef>Activity_Verify</bpmn:flowNodeRef>
                    <bpmn:flowNodeRef>Gateway_Verified</bpmn:flowNodeRef>
                    <bpmn:flowNodeRef>Activity_Open</bpmn:flowNodeRef>
                    <bpmn:flowNodeRef>Activity_Reject</bpmn:flowNodeRef>
                    <bpmn:flowNodeRef>EndEvent_Onboarded</bpmn:flowNodeRef>
                  </bpmn:lane>
                </bpmn:laneSet>
                <bpmn:startEvent id="StartEvent_Applied" name="Application received">
                  <bpmn:outgoing>SF_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:userTask id="Activity_Capture" name="UC-101 Capture Applicant Details">
                  <bpmn:incoming>SF_1</bpmn:incoming>
                  <bpmn:outgoing>SF_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:userTask id="Activity_Verify" name="UC-102 Verify Identity">
                  <bpmn:incoming>SF_2</bpmn:incoming>
                  <bpmn:outgoing>SF_3</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:exclusiveGateway id="Gateway_Verified" name="Identity verified?">
                  <bpmn:incoming>SF_3</bpmn:incoming>
                  <bpmn:outgoing>SF_Yes</bpmn:outgoing>
                  <bpmn:outgoing>SF_No</bpmn:outgoing>
                </bpmn:exclusiveGateway>
                <bpmn:userTask id="Activity_Open" name="UC-103 Open Account">
                  <bpmn:incoming>SF_Yes</bpmn:incoming>
                  <bpmn:outgoing>SF_4</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:userTask id="Activity_Reject" name="UC-104 Record Rejection">
                  <bpmn:incoming>SF_No</bpmn:incoming>
                  <bpmn:outgoing>SF_5</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:endEvent id="EndEvent_Onboarded" name="Application closed">
                  <bpmn:incoming>SF_4</bpmn:incoming>
                  <bpmn:incoming>SF_5</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="SF_1" sourceRef="StartEvent_Applied" targetRef="Activity_Capture"/>
                <bpmn:sequenceFlow id="SF_2" sourceRef="Activity_Capture" targetRef="Activity_Verify"/>
                <bpmn:sequenceFlow id="SF_3" sourceRef="Activity_Verify" targetRef="Gateway_Verified"/>
                <bpmn:sequenceFlow id="SF_Yes" name="verified" sourceRef="Gateway_Verified" targetRef="Activity_Open"/>
                <bpmn:sequenceFlow id="SF_No" name="not verified" sourceRef="Gateway_Verified" targetRef="Activity_Reject"/>
                <bpmn:sequenceFlow id="SF_4" sourceRef="Activity_Open" targetRef="EndEvent_Onboarded"/>
                <bpmn:sequenceFlow id="SF_5" sourceRef="Activity_Reject" targetRef="EndEvent_Onboarded"/>
              </bpmn:process>
              <bpmndi:BPMNDiagram id="BPMNDiagram_2">
                <bpmndi:BPMNPlane id="BPMNPlane_2" bpmnElement="Collaboration_CustomerOnboarding">
                  <bpmndi:BPMNShape id="Participant_BackOffice_di" bpmnElement="Participant_BackOffice" isHorizontal="true">
                    <dc:Bounds x="160" y="80" width="900" height="300"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Lane_Clerk_di" bpmnElement="Lane_Clerk" isHorizontal="true">
                    <dc:Bounds x="190" y="80" width="870" height="300"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="StartEvent_Applied_di" bpmnElement="StartEvent_Applied">
                    <dc:Bounds x="232" y="142" width="36" height="36"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="208" y="185" width="85" height="27"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_Capture_di" bpmnElement="Activity_Capture">
                    <dc:Bounds x="310" y="120" width="100" height="80"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_Verify_di" bpmnElement="Activity_Verify">
                    <dc:Bounds x="460" y="120" width="100" height="80"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Gateway_Verified_di" bpmnElement="Gateway_Verified" isMarkerVisible="true">
                    <dc:Bounds x="610" y="135" width="50" height="50"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="596" y="105" width="79" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_Open_di" bpmnElement="Activity_Open">
                    <dc:Bounds x="710" y="120" width="100" height="80"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_Reject_di" bpmnElement="Activity_Reject">
                    <dc:Bounds x="710" y="240" width="100" height="80"/>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="EndEvent_Onboarded_di" bpmnElement="EndEvent_Onboarded">
                    <dc:Bounds x="950" y="142" width="36" height="36"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="928" y="185" width="81" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="SF_1_di" bpmnElement="SF_1">
                    <di:waypoint x="268" y="160"/>
                    <di:waypoint x="310" y="160"/>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="SF_2_di" bpmnElement="SF_2">
                    <di:waypoint x="410" y="160"/>
                    <di:waypoint x="460" y="160"/>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="SF_3_di" bpmnElement="SF_3">
                    <di:waypoint x="560" y="160"/>
                    <di:waypoint x="610" y="160"/>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="SF_Yes_di" bpmnElement="SF_Yes">
                    <di:waypoint x="660" y="160"/>
                    <di:waypoint x="710" y="160"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="665" y="142" width="42" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="SF_No_di" bpmnElement="SF_No">
                    <di:waypoint x="635" y="185"/>
                    <di:waypoint x="635" y="280"/>
                    <di:waypoint x="710" y="280"/>
                    <bpmndi:BPMNLabel><dc:Bounds x="640" y="256" width="63" height="14"/></bpmndi:BPMNLabel>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="SF_4_di" bpmnElement="SF_4">
                    <di:waypoint x="810" y="160"/>
                    <di:waypoint x="950" y="160"/>
                  </bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="SF_5_di" bpmnElement="SF_5">
                    <di:waypoint x="810" y="280"/>
                    <di:waypoint x="968" y="280"/>
                    <di:waypoint x="968" y="178"/>
                  </bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;
}


