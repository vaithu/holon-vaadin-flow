package com.iyensoft.loadtest.sample.crm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.theme.lumo.Lumo;
import com.vaadin.flow.component.dependency.StyleSheet;

/**
 * Sample application under test. It deliberately does not enable server push: Vaadin's own
 * load-testing guidance notes that HAR recording cannot capture WebSocket traffic.
 */
@SpringBootApplication
@StyleSheet(Lumo.STYLESHEET)
public class CrmApplication implements AppShellConfigurator {

	public static void main(String[] args) {
		SpringApplication.run(CrmApplication.class, args);
	}
}
