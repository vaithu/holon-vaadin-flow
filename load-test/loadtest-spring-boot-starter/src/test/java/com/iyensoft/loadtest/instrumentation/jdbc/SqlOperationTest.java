package com.iyensoft.loadtest.instrumentation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SqlOperationTest {

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"SELECT 1|select",
			"  select * from t|select",
			"(SELECT 1) UNION (SELECT 2)|select",
			"-- note\\nUPDATE t SET a = 1|update",
			"/* hint */ insert into t values (1)|insert",
			"DELETE FROM t|delete",
			"WITH x AS (SELECT 1) SELECT * FROM x|with",
			"{call proc(?)}|call",
			"CALL proc()|call",
			"CREATE TABLE t (a int)|ddl",
			"commit|transaction",
			"VACUUM|other",
			"|other" })
	void classifiesByFirstKeyword(String sql, String expected) {
		assertThat(SqlOperation.of(sql == null ? null : sql.replace("\\n", "\n"))).isEqualTo(expected);
	}
}
