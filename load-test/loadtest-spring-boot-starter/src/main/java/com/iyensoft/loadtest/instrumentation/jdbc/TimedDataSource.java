package com.iyensoft.loadtest.instrumentation.jdbc;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import java.util.function.Supplier;

import javax.sql.DataSource;

import org.springframework.jdbc.datasource.DelegatingDataSource;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;

/**
 * Wraps the application's {@link DataSource} and observes every statement execution as
 * {@code jdbc.statement} (timer tagged {@code operation} and {@code error}; a span when tracing is
 * on). The SQL text is never recorded, only its operation, so cardinality stays bounded and no data
 * leaks into metrics. Time covers execution until the driver returns, not result-set iteration.
 *
 * <p>Pool metrics and {@code unwrap} keep working: this is a {@link DelegatingDataSource}.
 */
public class TimedDataSource extends DelegatingDataSource {

	public static final String OBSERVATION = "jdbc.statement";

	private static final Set<String> EXECUTE_METHODS = Set.of("execute", "executeQuery", "executeUpdate",
			"executeLargeUpdate", "executeBatch", "executeLargeBatch");

	private final Supplier<ObservationRegistry> registrySupplier;
	private volatile ObservationRegistry registry;

	public TimedDataSource(DataSource target, ObservationRegistry registry) {
		this(target, () -> registry);
	}

	/** @param registry resolved on first use, so the registry bean need not exist yet when wrapping */
	public TimedDataSource(DataSource target, Supplier<ObservationRegistry> registry) {
		super(target);
		this.registrySupplier = registry;
	}

	private ObservationRegistry registry() {
		ObservationRegistry r = registry;
		if (r == null) {
			r = registrySupplier.get();
			registry = r;
		}
		return r;
	}

	@Override
	public Connection getConnection() throws SQLException {
		return connection(obtainTargetDataSource().getConnection());
	}

	@Override
	public Connection getConnection(String username, String password) throws SQLException {
		return connection(obtainTargetDataSource().getConnection(username, password));
	}

	private Connection connection(Connection target) {
		return (Connection) Proxy.newProxyInstance(TimedDataSource.class.getClassLoader(),
				new Class<?>[] { Connection.class }, new ConnectionHandler(target));
	}

	private final class ConnectionHandler implements InvocationHandler {

		private final Connection target;

		ConnectionHandler(Connection target) {
			this.target = target;
		}

		@Override
		public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
			switch (method.getName()) {
				case "equals":
					return proxy == args[0];
				case "hashCode":
					return System.identityHashCode(proxy);
				case "unwrap":
					if (((Class<?>) args[0]).isInstance(proxy)) {
						return proxy;
					}
					break;
				case "isWrapperFor":
					if (((Class<?>) args[0]).isInstance(proxy)) {
						return true;
					}
					break;
				default:
					break;
			}
			Object result = invokeTarget(target, method, args);
			if (result instanceof Statement statement) {
				String sql = args != null && args.length > 0 && args[0] instanceof String s ? s : null;
				Class<?> type = result instanceof CallableStatement ? CallableStatement.class
						: result instanceof PreparedStatement ? PreparedStatement.class : Statement.class;
				if (method.getReturnType().isAssignableFrom(type)) {
					return Proxy.newProxyInstance(TimedDataSource.class.getClassLoader(), new Class<?>[] { type },
							new StatementHandler(statement, (Connection) proxy, sql));
				}
			}
			return result;
		}
	}

	private final class StatementHandler implements InvocationHandler {

		private final Statement target;
		private final Connection connectionProxy;
		private final String preparedSql;
		private String batchSql;

		StatementHandler(Statement target, Connection connectionProxy, String preparedSql) {
			this.target = target;
			this.connectionProxy = connectionProxy;
			this.preparedSql = preparedSql;
		}

		@Override
		public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
			String name = method.getName();
			switch (name) {
				case "equals":
					return proxy == args[0];
				case "hashCode":
					return System.identityHashCode(proxy);
				case "getConnection":
					return connectionProxy;
				case "unwrap":
					if (((Class<?>) args[0]).isInstance(proxy)) {
						return proxy;
					}
					break;
				case "isWrapperFor":
					if (((Class<?>) args[0]).isInstance(proxy)) {
						return true;
					}
					break;
				case "addBatch":
					if (batchSql == null && args != null && args.length == 1 && args[0] instanceof String s) {
						batchSql = s;
					}
					break;
				default:
					break;
			}
			if (!EXECUTE_METHODS.contains(name)) {
				return invokeTarget(target, method, args);
			}
			String sql = args != null && args.length > 0 && args[0] instanceof String s ? s
					: preparedSql != null ? preparedSql : batchSql;
			String operation = SqlOperation.of(sql);
			boolean batch = name.endsWith("Batch");
			if (batch) {
				batchSql = null;
			}
			Observation observation = Observation.createNotStarted(OBSERVATION, registry())
					.contextualName("jdbc " + operation)
					.lowCardinalityKeyValue("operation", operation)
					.lowCardinalityKeyValue("batch", Boolean.toString(batch))
					.start();
			try (Observation.Scope scope = observation.openScope()) {
				return invokeTarget(target, method, args);
			} catch (Throwable t) {
				observation.error(t);
				throw t;
			} finally {
				observation.stop();
			}
		}
	}

	private static Object invokeTarget(Object target, Method method, Object[] args) throws Throwable {
		try {
			return method.invoke(target, args);
		} catch (InvocationTargetException e) {
			throw e.getTargetException();
		}
	}
}
