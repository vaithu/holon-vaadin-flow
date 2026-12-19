package com.holonplatform.vaadin.flow.demo.data;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Tops the customer table up to {@code demo.seed.customers} rows so large-list behaviour (lazy scrolling, index
 * lookups) can be tried by hand. Off by default; enable with {@code demo.seed.customers=10000}, for instance in
 * {@code demo/config/application.properties}.
 */
@Component
class CustomerSeeder implements ApplicationRunner {

    private static final String[] PREFIX = { "Acme", "Borealis", "Cobalt", "Delta", "Evergreen", "Falcon", "Granite",
            "Harbor", "Ion", "Juniper", "Kestrel", "Lumen", "Meridian", "Nimbus", "Orion", "Pioneer", "Quartz",
            "Redwood", "Summit", "Titan", "Umbra", "Vertex", "Willow", "Xenon", "Yonder", "Zephyr" };
    private static final String[] SUFFIX = { "Systems", "Logistics", "Foods", "Health", "Robotics", "Energy",
            "Capital", "Media", "Labs", "Retail", "Networks", "Industries" };
    private static final String[] CITY = { "Berlin", "Madrid", "Paris", "Vienna", "Prague", "Helsinki", "Lisbon",
            "Oslo", "Munich", "Milan" };
    private static final String[] TIER = { "T1", "T2", "T3" };
    private static final String[] STATUS = { "Active", "Active", "Active", "Onboarding", "Trial" };

    private final JdbcTemplate jdbc;
    private final int target;

    CustomerSeeder(JdbcTemplate jdbc, @Value("${demo.seed.customers:0}") int target) {
        this.jdbc = jdbc;
        this.target = target;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer existing = jdbc.queryForObject("select count(*) from crm_customer", Integer.class);
        int missing = target - (existing == null ? 0 : existing);
        if (missing <= 0) {
            return;
        }
        int offset = existing == null ? 0 : existing;
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.batchUpdate("insert into crm_customer (number, name, legal_name, vat_id, city, region, tier, status, "
                + "owner, industry, payment_terms, open_ar, arr, open_orders, contacts, overdue_days, vip, "
                + "last_activity, created_at) values (?, ?, ?, ?, ?, 'EMEA', ?, ?, 'Seed Owner', 'Technology', 'Net 30', "
                + "?, ?, 0, 1, 0, false, ?, ?)", new BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(PreparedStatement ps, int i) throws SQLException {
                        int n = offset + i;
                        String name = "%s %s %05d".formatted(PREFIX[n % PREFIX.length],
                                SUFFIX[(n / PREFIX.length) % SUFFIX.length], n);
                        ps.setString(1, "C-SEED-%06d".formatted(n));
                        ps.setString(2, name);
                        ps.setString(3, name);
                        ps.setString(4, "XX %08d".formatted(n));
                        ps.setString(5, CITY[n % CITY.length]);
                        ps.setString(6, TIER[n % TIER.length]);
                        ps.setString(7, STATUS[n % STATUS.length]);
                        ps.setBigDecimal(8, java.math.BigDecimal.valueOf((n % 50) * 100L));
                        ps.setBigDecimal(9, java.math.BigDecimal.valueOf(10_000L + (n % 90) * 1000L));
                        ps.setTimestamp(10, now);
                        ps.setObject(11, java.time.OffsetDateTime.ofInstant(
                                now.toInstant().minusSeconds(missing - i), java.time.ZoneOffset.UTC));
                    }

                    @Override
                    public int getBatchSize() {
                        return missing;
                    }
                });
    }
}
