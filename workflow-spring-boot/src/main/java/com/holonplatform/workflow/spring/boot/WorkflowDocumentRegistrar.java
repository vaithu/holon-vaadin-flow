package com.holonplatform.workflow.spring.boot;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.workflow.api.DocumentNumberGenerator;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowDocuments;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.core.persistence.datastore.DatastoreWorkflowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.config.RuntimeBeanReference;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.ResolvableType;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.util.ClassUtils;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds the application's {@link WorkflowDocument} entities and wires the whole
 * persistence and engine layer around them, so an application only has to
 * declare the document itself.
 *
 * <p>For every concrete {@code WorkflowDocument} subclass in the
 * application's packages — the auto-configuration packages plus anything
 * listed in {@code @EntityScan} — it registers, unless the application already
 * declared an equivalent bean:
 * <ul>
 *   <li>a {@link DatastoreWorkflowRepository} typed on the document, injectable
 *       as {@code WorkflowRepository<Order>} — the generics are declared on the
 *       bean definition, so injection resolves by document type;</li>
 *   <li>a {@link DefaultWorkflowEngine} typed on the document, injectable as
 *       {@code DefaultWorkflowEngine<Order>}, so views and services never go
 *       through {@link WorkflowAutoConfiguration.WorkflowEngines} by hand.</li>
 * </ul>
 *
 * <p>It also makes the engine's own entities visible to JPA, so applications do
 * not have to list the workflow package in their {@code @EntityScan}.
 *
 * <p>Applications that need extra queries can still declare their own
 * {@code OrderRepository extends DatastoreWorkflowRepository<Order>} bean; it
 * takes precedence and no duplicate is registered.
 */
class WorkflowDocumentRegistrar implements BeanFactoryPostProcessor {

    private static final Logger LOG = LoggerFactory.getLogger(WorkflowDocumentRegistrar.class);

    /** Where the engine's own Datastore entities live. */
    static final String WORKFLOW_ENTITY_PACKAGE =
            "com.holonplatform.workflow.core.persistence.datastore";

    private static final String ENTITY_SCAN_PACKAGES =
            "org.springframework.boot.persistence.autoconfigure.EntityScanPackages";

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        System.out.println("WFPROBE registrar invoked, registry=" + (beanFactory instanceof BeanDefinitionRegistry));
        if (!(beanFactory instanceof BeanDefinitionRegistry registry)) {
            return;
        }
        List<String> autoConfigurationPackages = autoConfigurationPackages(beanFactory);
        List<String> entityScanPackages = declaredEntityScanPackages(beanFactory);

        // Documents live wherever the application keeps its entities: the
        // auto-configuration packages, plus anything it added with @EntityScan.
        Set<String> searchPackages = new LinkedHashSet<>(autoConfigurationPackages);
        searchPackages.addAll(entityScanPackages);

        registerWorkflowEntityPackage(registry, entityScanPackages, autoConfigurationPackages);
        System.out.println("WFPROBE entityScan after=" + declaredEntityScanPackages(beanFactory));

        Set<Class<? extends WorkflowDocument>> documents = scanForDocuments(searchPackages);
        System.out.println("WFPROBE search=" + searchPackages + " documents=" + documents);
        for (Class<? extends WorkflowDocument> documentClass : documents) {
            String repositoryName = registerRepositoryIfMissing(registry, beanFactory, documentClass);
            System.out.println("WFPROBE registered=" + repositoryName + " matches="
                    + java.util.Arrays.toString(beanFactory.getBeanNamesForType(
                            ResolvableType.forClassWithGenerics(WorkflowRepository.class, documentClass), true, false))
                    + " rawMatches=" + java.util.Arrays.toString(
                            beanFactory.getBeanNamesForType(WorkflowRepository.class, true, false)));
            registerTypedEngineIfMissing(registry, beanFactory, documentClass);
            LOG.info("Workflow document {} (type '{}') wired through repository bean '{}'",
                    documentClass.getSimpleName(), WorkflowDocuments.documentTypeOf(documentClass),
                    repositoryName);
        }
        if (documents.isEmpty()) {
            LOG.warn("No WorkflowDocument entity found in {}; the workflow engine has nothing to drive. "
                            + "Make sure the document class is in the application's packages or in an "
                            + "@EntityScan package.", searchPackages);
        }
    }

    // ------------------------------------------------------------------ discovery

    private static List<String> autoConfigurationPackages(ConfigurableListableBeanFactory beanFactory) {
        try {
            return AutoConfigurationPackages.has(beanFactory)
                    ? AutoConfigurationPackages.get(beanFactory)
                    : List.of();
        } catch (IllegalStateException notAvailable) {
            return List.of();
        }
    }

    private Set<Class<? extends WorkflowDocument>> scanForDocuments(Set<String> basePackages) {
        if (basePackages.isEmpty()) {
            return Set.of();
        }
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false) {
                    @Override
                    protected boolean isCandidateComponent(
                            org.springframework.beans.factory.annotation.AnnotatedBeanDefinition definition) {
                        // Documents are plain entities, not Spring components: accept any
                        // concrete, independently instantiable class.
                        return definition.getMetadata().isIndependent()
                                && !definition.getMetadata().isAbstract();
                    }
                };
        scanner.addIncludeFilter(new AssignableTypeFilter(WorkflowDocument.class));

        Set<Class<? extends WorkflowDocument>> documents = new LinkedHashSet<>();
        for (String basePackage : basePackages) {
            scanner.findCandidateComponents(basePackage).forEach(candidate -> {
                String className = candidate.getBeanClassName();
                if (className == null) {
                    return;
                }
                try {
                    Class<?> type = ClassUtils.forName(className, getClass().getClassLoader());
                    documents.add(type.asSubclass(WorkflowDocument.class));
                } catch (ClassNotFoundException | LinkageError e) {
                    LOG.warn("Skipping workflow document candidate {}: {}", className, e.toString());
                }
            });
        }
        return documents;
    }

    // ------------------------------------------------------------------ registration

    private String registerRepositoryIfMissing(BeanDefinitionRegistry registry,
                                               ConfigurableListableBeanFactory beanFactory,
                                               Class<? extends WorkflowDocument> documentClass) {
        ResolvableType repositoryType =
                ResolvableType.forClassWithGenerics(WorkflowRepository.class, documentClass);
        String[] existing = beanFactory.getBeanNamesForType(repositoryType, true, false);
        if (existing.length > 0) {
            return existing[0];
        }
        RootBeanDefinition definition = new RootBeanDefinition(DatastoreWorkflowRepository.class);
        definition.setTargetType(
                ResolvableType.forClassWithGenerics(DatastoreWorkflowRepository.class, documentClass));
        definition.getConstructorArgumentValues()
                .addIndexedArgumentValue(0, new RuntimeBeanReference(Datastore.class));
        definition.getConstructorArgumentValues().addIndexedArgumentValue(1, documentClass);
        definition.getConstructorArgumentValues()
                .addIndexedArgumentValue(2, new RuntimeBeanReference(DocumentNumberGenerator.class));
        definition.getConstructorArgumentValues()
                .addIndexedArgumentValue(3, Clock.systemDefaultZone());
        String name = beanName(documentClass, "WorkflowRepository");
        registry.registerBeanDefinition(name, definition);
        return name;
    }

    private void registerTypedEngineIfMissing(BeanDefinitionRegistry registry,
                                              ConfigurableListableBeanFactory beanFactory,
                                              Class<? extends WorkflowDocument> documentClass) {
        ResolvableType engineType =
                ResolvableType.forClassWithGenerics(DefaultWorkflowEngine.class, documentClass);
        if (beanFactory.getBeanNamesForType(engineType, true, false).length > 0) {
            return;
        }
        String[] holders = beanFactory.getBeanNamesForType(
                WorkflowAutoConfiguration.WorkflowEngines.class, true, false);
        if (holders.length == 0) {
            return; // no engine holder (engine auto-configuration switched off)
        }
        RootBeanDefinition definition = new RootBeanDefinition();
        definition.setFactoryBeanName(holders[0]);
        definition.setFactoryMethodName("forDocumentClass");
        definition.getConstructorArgumentValues().addGenericArgumentValue(documentClass);
        definition.setTargetType(engineType);
        registry.registerBeanDefinition(beanName(documentClass, "WorkflowEngine"), definition);
    }

    /**
     * Makes the workflow entities visible to JPA without the application
     * listing them. When the application does not use {@code @EntityScan} at
     * all, the auto-configuration packages are registered alongside, because
     * declaring any entity-scan package replaces Spring Boot's default of
     * scanning those packages.
     */
    private void registerWorkflowEntityPackage(BeanDefinitionRegistry registry,
                                               List<String> declaredEntityScanPackages,
                                               List<String> autoConfigurationPackages) {
        if (!ClassUtils.isPresent(ENTITY_SCAN_PACKAGES, getClass().getClassLoader())) {
            return; // no Spring Data JPA on the classpath
        }
        List<String> packages = new ArrayList<>();
        packages.add(WORKFLOW_ENTITY_PACKAGE);
        if (declaredEntityScanPackages.isEmpty()) {
            packages.addAll(autoConfigurationPackages);
        }
        org.springframework.boot.persistence.autoconfigure.EntityScanPackages
                .register(registry, packages);
    }

    /** The packages the application itself declared with {@code @EntityScan}, if any. */
    private List<String> declaredEntityScanPackages(ConfigurableListableBeanFactory beanFactory) {
        if (!ClassUtils.isPresent(ENTITY_SCAN_PACKAGES, getClass().getClassLoader())) {
            return List.of();
        }
        return org.springframework.boot.persistence.autoconfigure.EntityScanPackages
                .get(beanFactory).getPackageNames();
    }

    private static String beanName(Class<?> documentClass, String suffix) {
        String simpleName = documentClass.getSimpleName();
        return Character.toLowerCase(simpleName.charAt(0)) + simpleName.substring(1) + suffix;
    }
}
