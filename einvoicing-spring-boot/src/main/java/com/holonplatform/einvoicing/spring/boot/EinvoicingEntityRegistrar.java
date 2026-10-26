package com.holonplatform.einvoicing.spring.boot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.config.ConstructorArgumentValues.ValueHolder;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.util.ClassUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes the engine's own Datastore entities visible to JPA, so applications do
 * not have to list the einvoicing persistence package in their
 * {@code @EntityScan}.
 * <p>
 * Unlike the {@code workflow} starter's document registrar, nothing here
 * depends on the application's own classes: the engine has a fixed, small set
 * of persistence entities (compliance records, transport documents, submission
 * records, policies, idempotency entries), none of which are scanned from the
 * application's packages.
 */
class EinvoicingEntityRegistrar implements BeanFactoryPostProcessor {

    private static final Logger LOG = LoggerFactory.getLogger(EinvoicingEntityRegistrar.class);

    /** Where the engine's own Datastore entities live. */
    static final String EINVOICING_ENTITY_PACKAGE = "com.holonplatform.einvoicing.core.persistence.datastore";

    private static final String ENTITY_SCAN_PACKAGES =
            "org.springframework.boot.persistence.autoconfigure.EntityScanPackages";

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        if (!(beanFactory instanceof BeanDefinitionRegistry registry)) {
            return;
        }
        if (!ClassUtils.isPresent(ENTITY_SCAN_PACKAGES, getClass().getClassLoader())) {
            return; // no Spring Data JPA on the classpath
        }
        List<String> declared = declaredEntityScanPackages(registry);
        List<String> packages = new ArrayList<>();
        packages.add(EINVOICING_ENTITY_PACKAGE);
        if (declared.isEmpty()) {
            // Declaring any entity-scan package replaces Spring Boot's default of scanning the
            // auto-configuration packages, so keep those visible alongside ours.
            packages.addAll(autoConfigurationPackages(beanFactory));
        }
        org.springframework.boot.persistence.autoconfigure.EntityScanPackages.register(registry, packages);
        LOG.debug("Registered {} for JPA entity scanning", EINVOICING_ENTITY_PACKAGE);
    }

    private static List<String> autoConfigurationPackages(ConfigurableListableBeanFactory beanFactory) {
        try {
            return AutoConfigurationPackages.has(beanFactory) ? AutoConfigurationPackages.get(beanFactory)
                    : List.of();
        } catch (IllegalStateException notAvailable) {
            return List.of();
        }
    }

    /**
     * The packages the application itself declared with {@code @EntityScan}, if
     * any, read from the bean definition: calling
     * {@code EntityScanPackages.get(beanFactory)} here would instantiate the
     * singleton before this post-processor can contribute to it.
     */
    private List<String> declaredEntityScanPackages(BeanDefinitionRegistry registry) {
        if (!registry.containsBeanDefinition(ENTITY_SCAN_PACKAGES)) {
            return List.of();
        }
        ValueHolder packages = registry.getBeanDefinition(ENTITY_SCAN_PACKAGES)
                .getConstructorArgumentValues().getIndexedArgumentValue(0, String[].class);
        if (packages == null || !(packages.getValue() instanceof String[] names)) {
            return List.of();
        }
        return List.of(names);
    }
}
