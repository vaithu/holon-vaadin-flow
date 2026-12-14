package com.iyensoft.loadtest.instrumentation.db;

import javax.sql.DataSource;

/**
 * Creates a {@link DatabaseMonitor} for the database products it supports. Declare additional
 * providers as Spring beans; the first one supporting the application's database is used.
 */
public interface DatabaseMonitorProvider {

	/** @param databaseProductName {@link java.sql.DatabaseMetaData#getDatabaseProductName()} */
	boolean supports(String databaseProductName);

	DatabaseMonitor create(DataSource dataSource);
}
