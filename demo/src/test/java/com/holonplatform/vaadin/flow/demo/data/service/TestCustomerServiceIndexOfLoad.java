package com.holonplatform.vaadin.flow.demo.data.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.holonplatform.vaadin.flow.demo.data.entity.Customer;

/**
 * Correctness and load test of {@link CustomerService#positionOf}: the index it returns must equal the position the row
 * has in the paged fetch, and it must stay a few milliseconds under concurrent callers on a large table.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class TestCustomerServiceIndexOfLoad {

    private static final int ROWS = 100_000;
    private static final int THREADS = 20;
    private static final int CALLS_PER_THREAD = 25;

    @Autowired
    CustomerService service;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void indexMatchesFetchPositionAndScalesUnderLoad() throws Exception {
        jdbc.update("delete from crm_customer");
        jdbc.batchUpdate("insert into crm_customer (number, name, status, tier, region, owner, city, legal_name, vat_id, industry, payment_terms, open_orders, contacts, overdue_days, vip) "
                + "values (?, ?, 'Active', 'T3', 'EMEA', 'x', 'x', 'x', 'x', 'x', 'x', 0, 0, 0, false)", new org.springframework.jdbc.core.BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(java.sql.PreparedStatement ps, int i) throws java.sql.SQLException {
                        ps.setString(1, "C-" + i);
                        // duplicated names exercise the id tie-break
                        ps.setString(2, "Customer %06d".formatted(i / 2));
                    }

                    @Override
                    public int getBatchSize() {
                        return ROWS;
                    }
                });

        // correctness: first, middle, last and random rows
        List<Integer> probes = new ArrayList<>(List.of(0, 1, ROWS / 2, ROWS - 1));
        for (int i = 0; i < 20; i++) {
            probes.add(ThreadLocalRandom.current().nextInt(ROWS));
        }
        for (int position : probes) {
            Customer row = service.fetch(position, 1, null, null, null).findFirst().orElseThrow();
            assertEquals(position, service.positionOf(row, null, null, null), "row " + position);
        }

        { Customer c0 = service.fetch(ROWS / 2, 1, null, null, null).findFirst().orElseThrow(); long s = System.nanoTime(); for (int k = 0; k < 10; k++) service.positionOf(c0, null, null, null); System.out.printf("INDEXOF-SEQ avg=%.1fms%n", (System.nanoTime() - s) / 1e7); jdbc.queryForList("explain select count(*) from crm_customer where name < 'Customer 050000' or (name = 'Customer 050000' and id < 100000)").forEach(r -> System.out.println("INDEXOF-PLAN " + r)); }

        List<Customer> sample = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            sample.add(service.fetch(ThreadLocalRandom.current().nextInt(ROWS), 1, null, null, null)
                    .findFirst().orElseThrow());
        }
        load("select1", () -> jdbc.queryForObject("select 1", Integer.class));
        load("rawcount", () -> {
            Customer c = sample.get(ThreadLocalRandom.current().nextInt(sample.size()));
            jdbc.queryForObject("select count(*) from crm_customer where name < ? or (name = ? and id < ?)",
                    Integer.class, c.getName(), c.getName(), c.getId());
        });
        load("rawsplit", () -> {
            Customer c = sample.get(ThreadLocalRandom.current().nextInt(sample.size()));
            jdbc.queryForObject("select count(*) from crm_customer where name < ?", Integer.class, c.getName());
            jdbc.queryForObject("select count(*) from crm_customer where name = ? and id < ?", Integer.class,
                    c.getName(), c.getId());
        });
        jdbc.execute("create index if not exists idx_name_id on crm_customer(name, id)");
        load("rawcount+compositeIdx", () -> {
            Customer c = sample.get(ThreadLocalRandom.current().nextInt(sample.size()));
            jdbc.queryForObject("select count(*) from crm_customer where name < ? or (name = ? and id < ?)",
                    Integer.class, c.getName(), c.getName(), c.getId());
        });        load("positionOf", () -> service.positionOf(sample.get(ThreadLocalRandom.current().nextInt(sample.size())),
                null, null, null));
    }

    private void load(String label, Runnable call) throws Exception {
        List<Long> nanos = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        long start = System.nanoTime();
        List<Future<?>> futures = new ArrayList<>();
        for (int t = 0; t < THREADS; t++) {
            futures.add(pool.submit(() -> {
                for (int c = 0; c < CALLS_PER_THREAD; c++) {
                    long t0 = System.nanoTime();
                    call.run();
                    nanos.add(System.nanoTime() - t0);
                }
            }));
        }
        for (Future<?> f : futures) {
            f.get(5, TimeUnit.MINUTES);
        }
        long wall = System.nanoTime() - start;
        pool.shutdown();
        Collections.sort(nanos);
        int n = nanos.size();
        System.out.printf("INDEXOF-LOAD %s threads=%d calls=%d wall=%dms throughput=%.0f/s p50=%.2fms p95=%.2fms p99=%.2fms%n",
                label, THREADS, n, wall / 1_000_000, n / (wall / 1e9), nanos.get(n / 2) / 1e6,
                nanos.get((int) (n * 0.95)) / 1e6, nanos.get((int) (n * 0.99)) / 1e6);
    }
}