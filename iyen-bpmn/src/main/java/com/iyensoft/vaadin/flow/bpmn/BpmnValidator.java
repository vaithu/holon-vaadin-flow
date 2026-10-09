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

import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.time.Duration;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Checks a BPMN 2.0 document for the mistakes that make a process fail to deploy, or deploy and
 * then misbehave.
 *
 * <h3>Descriptive diagrams are not broken processes</h3>
 * The single most important rule here is that <strong>every executable-process check is skipped
 * unless the process says {@code isExecutable="true"}</strong>.
 * <p>
 * Specification diagrams — the {@code .bpmn} files teams keep next to their use cases — routinely
 * have gateways whose outgoing flows carry human-readable labels instead of condition expressions,
 * and tasks with no assignee. That is entirely correct: nothing executes them. A validator that
 * reports those as errors produces a wall of false positives on valid documents, and gets turned
 * off. So this one asks what kind of document it is first.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * List<BpmnValidationIssue> issues = new BpmnValidator().validate(xml);
 *
 * if (issues.stream().anyMatch(BpmnValidationIssue::isError)) {
 *     // refuse to deploy, show the errors against their elements
 * }
 * }</pre>
 *
 * <h3>Scope</h3>
 * This is a pragmatic structural linter, not a BPMN schema validator and not a substitute for the
 * engine's own parsing. It reads the document with a namespace-aware, XXE-hardened DOM parser and
 * applies rules that catch the common, expensive mistakes.
 *
 * <p>Instances are immutable and thread-safe once configured.
 *
 * @since 12.0.1
 */
public final class BpmnValidator {

    private static final Set<String> DEFAULT_ENGINE_PREFIXES = Set.of("flowable");

    /** Implementation attributes any one of which makes a service task do something. */
    private static final List<String> SERVICE_IMPL_ATTRS =
            List.of("class", "expression", "delegateExpression", "type");

    /** Attributes any one of which makes a user task claimable. */
    private static final List<String> USER_ASSIGNMENT_ATTRS =
            List.of("assignee", "candidateGroups", "candidateUsers");

    private final Set<String> forbiddenClassPrefixes;
    private final Set<String> supportedTypes;

    /**
     * A validator targeting Flowable, rejecting Activiti and Camunda engine classes, and accepting
     * any BPMN element type.
     */
    public BpmnValidator() {
        this(Set.of("org.activiti.", "org.camunda."), Set.of());
    }

    private BpmnValidator(Set<String> forbiddenClassPrefixes, Set<String> supportedTypes) {
        this.forbiddenClassPrefixes = Set.copyOf(forbiddenClassPrefixes);
        this.supportedTypes = Set.copyOf(supportedTypes);
    }

    /**
     * Restricts the element types a document may contain, reporting anything else as an error.
     * <p>
     * This is where a restricted palette is actually <em>enforced</em>: hiding palette entries is
     * only a UX affordance, since a user can still change an element's type through the context
     * pad and imported XML can contain anything.
     *
     * <pre>{@code
     * validator.withSupportedTypes(Set.of(
     *         "startEvent", "endEvent", "userTask", "serviceTask",
     *         "exclusiveGateway", "sequenceFlow"));
     * }</pre>
     *
     * @param localTypeNames BPMN local element names, without namespace prefix; empty means "allow
     *                       anything"
     * @return a new validator; this one is unchanged
     */
    public BpmnValidator withSupportedTypes(Set<String> localTypeNames) {
        return new BpmnValidator(forbiddenClassPrefixes,
                (localTypeNames == null) ? Set.of() : localTypeNames);
    }

    /**
     * Replaces the set of Java package prefixes that must not appear in engine {@code class}
     * attributes.
     * <p>
     * The default rejects {@code org.activiti.} and {@code org.camunda.}, because a delegate
     * written against another engine's API is not on a Flowable classpath and fails at runtime
     * rather than at deploy time.
     *
     * @param prefixes package prefixes to reject
     * @return a new validator; this one is unchanged
     */
    public BpmnValidator withForbiddenClassPrefixes(Set<String> prefixes) {
        return new BpmnValidator((prefixes == null) ? Set.of() : prefixes, supportedTypes);
    }

    // =========================================================================
    // Validation
    // =========================================================================

    /**
     * Validates a BPMN 2.0 document.
     *
     * @param bpmnXml the document; {@code null} or blank yields a single error
     * @return the issues found, in document order, newest rule groups last; never {@code null} and
     *         empty when the document is clean
     */
    public List<BpmnValidationIssue> validate(String bpmnXml) {
        List<BpmnValidationIssue> issues = new ArrayList<>();

        if (bpmnXml == null || bpmnXml.isBlank()) {
            issues.add(BpmnValidationIssue.error("", "document.empty",
                    "The document is empty."));
            return issues;
        }

        Document document;
        try {
            document = parse(bpmnXml);
        } catch (Exception e) {
            issues.add(BpmnValidationIssue.error("", "document.malformed",
                    "The document is not well-formed XML: " + e.getMessage()));
            return issues;
        }

        Element definitions = document.getDocumentElement();
        if (definitions == null || !"definitions".equals(localName(definitions))) {
            issues.add(BpmnValidationIssue.error("", "document.not-bpmn",
                    "The root element is not <definitions>; this is not a BPMN document."));
            return issues;
        }

        List<Element> processes = childrenByLocalName(definitions, "process");
        if (processes.isEmpty()) {
            issues.add(BpmnValidationIssue.error("", "document.no-process",
                    "The document contains no <process> element."));
            return issues;
        }

        if (elementsByLocalName(definitions, "BPMNDiagram").isEmpty()) {
            issues.add(BpmnValidationIssue.warning("", "diagram.no-di",
                    "The document has no diagram interchange information, so it will import "
                    + "successfully but render as a blank canvas."));
        }

        for (Element process : processes) {
            validateProcess(process, issues);
        }
        return issues;
    }

    /**
     * Convenience for the common question.
     *
     * @param bpmnXml the document
     * @return whether the document is free of {@link BpmnValidationIssue.Severity#ERROR} issues
     */
    public boolean isDeployable(String bpmnXml) {
        return validate(bpmnXml).stream().noneMatch(BpmnValidationIssue::isError);
    }

    // =========================================================================

    private void validateProcess(Element process, List<BpmnValidationIssue> issues) {
        String processId = attr(process, "id");

        if (processId.isEmpty()) {
            issues.add(BpmnValidationIssue.error("", "process.no-id",
                    "A <process> element has no id."));
        }

        // --- structural rules, applied to every document ---------------------

        List<Element> flowNodes = collectFlowNodes(process);
        List<Element> flows = elementsByLocalName(process, "sequenceFlow");

        Set<String> knownIds = new HashSet<>();
        for (Element node : flowNodes) {
            knownIds.add(attr(node, "id"));
        }

        Set<String> withIncoming = new HashSet<>();
        Set<String> withOutgoing = new HashSet<>();

        for (Element flow : flows) {
            String flowId = attr(flow, "id");
            String source = attr(flow, "sourceRef");
            String target = attr(flow, "targetRef");

            if (source.isEmpty() || target.isEmpty()) {
                issues.add(BpmnValidationIssue.error(flowId, "flow.incomplete",
                        "Sequence flow is missing a sourceRef or targetRef."));
                continue;
            }
            if (!knownIds.contains(source)) {
                issues.add(BpmnValidationIssue.error(flowId, "flow.dangling-source",
                        "Sequence flow points at a source '" + source + "' that does not exist."));
            }
            if (!knownIds.contains(target)) {
                issues.add(BpmnValidationIssue.error(flowId, "flow.dangling-target",
                        "Sequence flow points at a target '" + target + "' that does not exist."));
            }
            withOutgoing.add(source);
            withIncoming.add(target);
        }

        boolean hasStart = false;
        boolean hasEnd = false;

        for (Element node : flowNodes) {
            String type = localName(node);
            String id = attr(node, "id");

            if ("startEvent".equals(type)) {
                hasStart = true;
            } else if ("endEvent".equals(type)) {
                hasEnd = true;
            }

            if (!supportedTypes.isEmpty() && !supportedTypes.contains(type)) {
                issues.add(BpmnValidationIssue.error(id, "element.unsupported-type",
                        "Element type '" + type + "' is not supported by this application."));
            }

            boolean isStart = "startEvent".equals(type);
            boolean isEnd = "endEvent".equals(type);
            boolean isBoundary = "boundaryEvent".equals(type);

            if (!isStart && !isBoundary && !withIncoming.contains(id)) {
                issues.add(BpmnValidationIssue.warning(id, "node.no-incoming",
                        "'" + label(node) + "' has no incoming sequence flow, so it can never be "
                        + "reached."));
            }
            if (!isEnd && !withOutgoing.contains(id)) {
                issues.add(BpmnValidationIssue.warning(id, "node.no-outgoing",
                        "'" + label(node) + "' has no outgoing sequence flow, so the process stops "
                        + "there without reaching an end event."));
            }

            validateBoundaryTimer(node, type, id, issues);
            validateEngineClasses(node, id, issues);
        }

        if (!hasStart) {
            issues.add(BpmnValidationIssue.error(processId, "process.no-start-event",
                    "The process has no start event, so it cannot be instantiated."));
        }
        if (!hasEnd) {
            issues.add(BpmnValidationIssue.warning(processId, "process.no-end-event",
                    "The process has no end event."));
        }

        // --- executable-only rules -------------------------------------------
        //
        // A descriptive diagram legitimately omits assignees and gateway conditions. Applying
        // these rules to one would produce nothing but false positives.

        if (!isExecutable(process)) {
            return;
        }

        if (attr(process, "name").isEmpty()) {
            issues.add(BpmnValidationIssue.warning(processId, "process.no-name",
                    "The executable process has no name; deployed definitions will be hard to "
                    + "identify."));
        }

        for (Element node : flowNodes) {
            String type = localName(node);
            String id = attr(node, "id");

            switch (type) {
                case "userTask" -> {
                    if (USER_ASSIGNMENT_ATTRS.stream().allMatch(a -> attr(node, a).isEmpty())) {
                        issues.add(BpmnValidationIssue.warning(id, "user-task.no-assignee",
                                "'" + label(node) + "' has no assignee, candidate users or "
                                + "candidate groups, so nobody will be able to claim it."));
                    }
                }
                case "serviceTask", "sendTask" -> {
                    if (SERVICE_IMPL_ATTRS.stream().allMatch(a -> attr(node, a).isEmpty())) {
                        issues.add(BpmnValidationIssue.warning(id, "service-task.no-implementation",
                                "'" + label(node) + "' has no class, expression or "
                                + "delegateExpression, so it will do nothing at runtime."));
                    }
                }
                case "exclusiveGateway", "inclusiveGateway" ->
                        validateGatewayConditions(node, id, flows, issues);
                default -> { /* no executable rule for this type */ }
            }
        }
    }

    /**
     * Every outgoing flow but one needs a condition. The exception is the gateway's declared
     * {@code default} flow — and if there is no default, one unconditioned flow means the engine's
     * routing depends on document order, which is not something to rely on.
     */
    private void validateGatewayConditions(Element gateway, String gatewayId,
            List<Element> allFlows, List<BpmnValidationIssue> issues) {

        String defaultFlow = attr(gateway, "default");

        List<Element> outgoing = allFlows.stream()
                .filter(f -> gatewayId.equals(attr(f, "sourceRef")))
                .toList();

        if (outgoing.size() < 2) {
            return; // a pass-through gateway needs no conditions
        }

        for (Element flow : outgoing) {
            String flowId = attr(flow, "id");
            boolean isDefault = !defaultFlow.isEmpty() && defaultFlow.equals(flowId);
            boolean hasCondition = !childrenByLocalName(flow, "conditionExpression").isEmpty();

            if (!isDefault && !hasCondition) {
                issues.add(BpmnValidationIssue.error(flowId, "gateway.missing-condition",
                        "Flow '" + label(flow) + "' out of gateway '" + label(gateway)
                        + "' has no condition and is not the gateway's default flow, so routing "
                        + "is undefined."));
            }
            if (isDefault && hasCondition) {
                issues.add(BpmnValidationIssue.warning(flowId, "gateway.default-has-condition",
                        "The default flow out of gateway '" + label(gateway) + "' also carries a "
                        + "condition, which is contradictory; the condition is ignored."));
            }
        }

        if (defaultFlow.isEmpty()) {
            issues.add(BpmnValidationIssue.warning(gatewayId, "gateway.no-default",
                    "Gateway '" + label(gateway) + "' has no default flow, so a process instance "
                    + "will fail if no condition matches."));
        }
    }

    private void validateBoundaryTimer(Element node, String type, String id,
            List<BpmnValidationIssue> issues) {

        if (!"boundaryEvent".equals(type) && !"intermediateCatchEvent".equals(type)) {
            return;
        }
        List<Element> timers = childrenByLocalName(node, "timerEventDefinition");
        if (timers.isEmpty()) {
            return;
        }

        if ("boundaryEvent".equals(type) && attr(node, "cancelActivity").isEmpty()) {
            issues.add(BpmnValidationIssue.warning(id, "timer.cancel-activity-unset",
                    "Boundary timer '" + label(node) + "' does not state cancelActivity, so "
                    + "whether it interrupts the activity depends on the engine's default."));
        }

        for (Element timer : timers) {
            for (Element duration : childrenByLocalName(timer, "timeDuration")) {
                String text = duration.getTextContent();
                if (text == null || text.isBlank()) {
                    continue;
                }
                String value = text.trim();
                // Expressions are resolved at runtime; only literals can be checked here.
                if (value.startsWith("${") || value.startsWith("#{")) {
                    continue;
                }
                if (!isIso8601Duration(value)) {
                    issues.add(BpmnValidationIssue.error(id, "timer.invalid-duration",
                            "Timer duration '" + value + "' is not a valid ISO-8601 duration "
                            + "(expected for example PT30M, PT2H or P1D)."));
                }
            }
        }
    }

    /** Rejects delegate classes written against an engine that is not on the runtime classpath. */
    private void validateEngineClasses(Element node, String id, List<BpmnValidationIssue> issues) {
        if (forbiddenClassPrefixes.isEmpty()) {
            return;
        }
        for (Element candidate : withSelfAndDescendants(node)) {
            NamedNodeMap attributes = candidate.getAttributes();
            for (int i = 0; i < attributes.getLength(); i++) {
                Attr attribute = (Attr) attributes.item(i);
                if (!"class".equals(stripPrefix(attribute.getName()))) {
                    continue;
                }
                String value = attribute.getValue();
                for (String forbidden : forbiddenClassPrefixes) {
                    if (value != null && value.startsWith(forbidden)) {
                        issues.add(BpmnValidationIssue.error(id, "engine.foreign-class",
                                "'" + value + "' belongs to a different process engine and will "
                                + "not be on the runtime classpath."));
                    }
                }
            }
        }
    }

    // =========================================================================
    // XML plumbing
    // =========================================================================

    /**
     * Parses with external entities and DTDs disabled.
     * <p>
     * BPMN files are frequently uploaded by users, which makes an unhardened parser an XXE
     * vulnerability: a crafted document could read local files or reach internal network services.
     */
    private static Document parse(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setNamespaceAware(true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
        // Without an explicit handler the parser writes "[Fatal Error] ..." to stderr before
        // throwing. Malformed uploads are an expected, handled condition here — they become an
        // issue in the returned list — so they must not spam the application log.
        builder.setErrorHandler(new ErrorHandler() {
            @Override
            public void warning(SAXParseException e) {
                // ignored: reported through the returned issue list
            }

            @Override
            public void error(SAXParseException e) throws SAXException {
                throw e;
            }

            @Override
            public void fatalError(SAXParseException e) throws SAXException {
                throw e;
            }
        });
        return builder.parse(new InputSource(new StringReader(xml)));
    }

    private static boolean isExecutable(Element process) {
        return "true".equalsIgnoreCase(attr(process, "isExecutable").trim());
    }

    /** Flow nodes are everything in the process that a sequence flow can attach to. */
    private static List<Element> collectFlowNodes(Element process) {
        Set<String> notFlowNodes = Set.of(
                "sequenceFlow", "laneSet", "lane", "documentation", "extensionElements",
                "dataObject", "dataObjectReference", "dataStoreReference", "property",
                "ioSpecification", "association", "textAnnotation");

        List<Element> nodes = new ArrayList<>();
        for (Element child : childElements(process)) {
            if (!notFlowNodes.contains(localName(child))) {
                nodes.add(child);
            }
        }
        // Sub-processes contain flow nodes too, but they form their own scope; the current rule
        // set deliberately stays at the top level rather than reporting confusing cross-scope
        // "unreachable" results.
        return nodes;
    }

    private static String label(Element element) {
        String name = attr(element, "name");
        return name.isEmpty() ? attr(element, "id") : name;
    }

    /** Reads an attribute by local name, whatever namespace prefix it carries. */
    private static String attr(Element element, String localName) {
        NamedNodeMap attributes = element.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
            Attr attribute = (Attr) attributes.item(i);
            if (localName.equals(stripPrefix(attribute.getName()))) {
                String value = attribute.getValue();
                return (value == null) ? "" : value;
            }
        }
        return "";
    }

    private static String stripPrefix(String qualifiedName) {
        int colon = qualifiedName.indexOf(':');
        return (colon < 0) ? qualifiedName : qualifiedName.substring(colon + 1);
    }

    private static String localName(Node node) {
        String local = node.getLocalName();
        return (local != null) ? local : stripPrefix(node.getNodeName());
    }

    private static List<Element> childElements(Element parent) {
        List<Element> result = new ArrayList<>();
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                result.add((Element) child);
            }
        }
        return result;
    }

    private static List<Element> childrenByLocalName(Element parent, String localName) {
        List<Element> result = new ArrayList<>();
        for (Element child : childElements(parent)) {
            if (localName.equals(localName(child))) {
                result.add(child);
            }
        }
        return result;
    }

    private static List<Element> elementsByLocalName(Element root, String localName) {
        List<Element> result = new ArrayList<>();
        NodeList all = root.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Node node = all.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && localName.equals(localName(node))) {
                result.add((Element) node);
            }
        }
        return result;
    }

    private static Set<Element> withSelfAndDescendants(Element element) {
        Set<Element> result = new LinkedHashSet<>();
        result.add(element);
        NodeList all = element.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Node node = all.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                result.add((Element) node);
            }
        }
        return Collections.unmodifiableSet(result);
    }

    /** Accepts both time-based ({@code PT30M}, {@code P1DT2H}) and date-based ({@code P1M}) forms. */
    private static boolean isIso8601Duration(String value) {
        String candidate = value.toUpperCase(Locale.ROOT);
        try {
            Duration.parse(candidate);
            return true;
        } catch (RuntimeException ignored) {
            // not a time-based duration; fall through
        }
        try {
            Period.parse(candidate);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }
}



