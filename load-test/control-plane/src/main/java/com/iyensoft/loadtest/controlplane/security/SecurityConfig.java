package com.iyensoft.loadtest.controlplane.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import com.iyensoft.loadtest.controlplane.ui.LoginView;
import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;

/**
 * Two chains: a stateless HTTP Basic chain for {@code /api/**} (workers and automation) and the Vaadin chain
 * with form login for the admin UI. Passwords are supplied at runtime and kept only as BCrypt hashes in memory.
 */
@Configuration
public class SecurityConfig {

	static final int MIN_PASSWORD_LENGTH = 12;

	@Bean
	@Order(1)
	SecurityFilterChain apiChain(HttpSecurity http) throws Exception {
		http.securityMatcher("/api/**")
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.POST, "/api/v1/workers/register", "/api/v1/workers/*/heartbeat",
								"/api/v1/runs/*/metrics", "/api/v1/runs/*/results/**", "/api/v1/runs/*/complete")
						.hasAnyRole(Roles.WORKER, Roles.ADMIN)
						.requestMatchers(HttpMethod.GET, "/api/v1/workers/*/assignments", "/api/v1/metric-definitions",
								"/api/v1/scenario-versions/*/artifacts", "/api/v1/scenario-versions/*/artifacts/*")
						.hasAnyRole(Roles.WORKER, Roles.ADMIN)
						.requestMatchers(HttpMethod.PUT, "/api/v1/runs/*/workers/*", "/api/v1/runs/*/evidence/*")
						.hasAnyRole(Roles.WORKER, Roles.ADMIN)
						.anyRequest().hasRole(Roles.ADMIN))
				.httpBasic(basic -> {
				})
				.csrf(csrf -> csrf.disable())
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
		return http.build();
	}

	@Bean
	SecurityFilterChain uiChain(HttpSecurity http) throws Exception {
		// Actuator runs on a separate, loopback-bound management port (see application.properties).
		// /error must stay reachable: API 401/403/500 responses are rendered there through this chain, and a login
		// redirect would hide the real status from API clients.
		http.authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/**", "/error").permitAll());
		http.with(VaadinSecurityConfigurer.vaadin(), vaadin -> vaadin.loginView(LoginView.class));
		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	UserDetailsService users(PasswordEncoder encoder,
			@Value("${loadtest.security.admin-username}") String adminUser,
			@Value("${loadtest.security.admin-password:}") String adminPassword,
			@Value("${loadtest.security.worker-username}") String workerUser,
			@Value("${loadtest.security.worker-password:}") String workerPassword) {
		require("loadtest.security.admin-password (CONTROL_PLANE_ADMIN_PASSWORD)", adminPassword);
		require("loadtest.security.worker-password (CONTROL_PLANE_WORKER_PASSWORD)", workerPassword);
		if (adminUser.equals(workerUser)) {
			throw new IllegalStateException("admin and worker usernames must differ");
		}
		return new InMemoryUserDetailsManager(
				User.withUsername(adminUser).password(encoder.encode(adminPassword.strip())).roles(Roles.ADMIN).build(),
				User.withUsername(workerUser).password(encoder.encode(workerPassword.strip())).roles(Roles.WORKER)
						.build());
	}

	private static void require(String name, String value) {
		if (value == null || value.strip().length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalStateException(name + " must be set to at least " + MIN_PASSWORD_LENGTH + " characters");
		}
	}
}
