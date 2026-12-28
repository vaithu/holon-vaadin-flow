package com.iyensoft.loadtest.controlplane;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.theme.lumo.Lumo;

/** Load-testing control plane: REST API for workers and automation plus a Vaadin admin UI. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@StyleSheet(Lumo.STYLESHEET)
public class ControlPlaneApplication implements AppShellConfigurator {

	public static void main(String[] args) {
		SpringApplication.run(ControlPlaneApplication.class, args);
	}
}
