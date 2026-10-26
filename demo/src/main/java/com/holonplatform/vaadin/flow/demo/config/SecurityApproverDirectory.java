package com.holonplatform.vaadin.flow.demo.config;

import com.holonplatform.workflow.api.ApproverDirectory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tells the workflow engine who holds which role by asking Spring Security,
 * so approver roles come from the application's user management instead of
 * being listed anywhere in the workflow code.
 *
 * <p>The engine matches the plain role names used in
 * {@code @RequiresApproval(approverRole = "manager")}, while Spring Security
 * authorities are conventionally {@code ROLE_MANAGER}; this class is where that
 * translation lives. Swapping the in-memory {@link UserDetailsService} for an
 * LDAP, JDBC or OAuth2-backed one needs no change here.
 *
 * <p>In a multi-tenant application the {@code tenantId} argument would select
 * the directory to query; the demo is single-tenant, so it is ignored.
 */
@Component
public class SecurityApproverDirectory implements ApproverDirectory {

    private static final String ROLE_PREFIX = "ROLE_";

    private final UserDetailsService users;

    public SecurityApproverDirectory(UserDetailsService users) {
        this.users = users;
    }

    @Override
    public Set<String> rolesOf(String tenantId, String userId) {
        try {
            return users.loadUserByUsername(userId).getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .map(SecurityApproverDirectory::toWorkflowRole)
                    .collect(Collectors.toSet());
        } catch (UsernameNotFoundException unknown) {
            return Set.of();
        }
    }

    private static String toWorkflowRole(String authority) {
        String role = authority.startsWith(ROLE_PREFIX) ? authority.substring(ROLE_PREFIX.length()) : authority;
        return role.toLowerCase(Locale.ROOT);
    }
}
