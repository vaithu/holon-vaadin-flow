package com.iyensoft.loadtest.sample.crm.security;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import com.iyensoft.loadtest.sample.crm.ui.LoginView;
import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;

@Configuration
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		// Actuator runs on a separate, loopback-bound management port (see application.properties).
		http.authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/**").permitAll());
		http.with(VaadinSecurityConfigurer.vaadin(), vaadin -> vaadin.loginView(LoginView.class));
		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/**
	 * Load-test accounts {@code user0001..userNNNN}. The shared password comes from the
	 * {@code CRM_TEST_PASSWORD} environment variable and is never stored in source or scenario files. Account
	 * {@code n} belongs to tenant {@link Tenants#forNumber(int)}.
	 */
	@Bean
	UserDetailsService users(PasswordEncoder encoder, @Value("${crm.test-users.count:2000}") int count,
			@Value("${crm.test-users.password}") String password) {
		if (password == null || password.isBlank()) {
			throw new IllegalStateException("crm.test-users.password (CRM_TEST_PASSWORD) must be set");
		}
		String encoded = encoder.encode(password);
		List<UserDetails> users = new ArrayList<>(count);
		for (int i = 1; i <= count; i++) {
			users.add(User.withUsername(username(i)).password(encoded)
					.authorities("ROLE_USER", Tenants.authority(Tenants.forNumber(i))).build());
		}
		return new InMemoryUserDetailsManager(users);
	}

	public static String username(int index) {
		return "user%04d".formatted(index);
	}
}
