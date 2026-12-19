package com.iyensoft.loadtest.controlplane.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.controlplane.definition.SecretScanner;
import com.iyensoft.loadtest.controlplane.domain.ConflictException;
import com.iyensoft.loadtest.controlplane.domain.NotFoundException;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.domain.Worker;
import com.iyensoft.loadtest.controlplane.store.RunStore;
import com.iyensoft.loadtest.controlplane.store.WorkerStore;

/** Worker registration, heartbeats and liveness. */
@Service
@Transactional
public class WorkerService {

	private static final Logger LOG = LoggerFactory.getLogger(WorkerService.class);

	private final WorkerStore workers;
	private final RunStore runs;
	private final WorkerProperties properties;
	private final RunService runService;

	public WorkerService(WorkerStore workers, RunStore runs, WorkerProperties properties, RunService runService) {
		this.workers = workers;
		this.runs = runs;
		this.properties = properties;
		this.runService = runService;
	}

	@Transactional(readOnly = true)
	public List<Worker> list() {
		return workers.findAll();
	}

	@Transactional(readOnly = true)
	public Worker get(UUID id) {
		return workers.findById(id).orElseThrow(() -> new NotFoundException("worker " + id + " not found"));
	}

	public Worker register(WorkerRegistration in) {
		if (in == null) {
			throw new ValidationException("request body is required");
		}
		List<String> errors = new ArrayList<>();
		Inputs.text("name", in.name(), 200, errors);
		Inputs.required("kind", in.kind(), errors);
		Inputs.text("host", in.host(), 200, errors);
		Inputs.optText("toolVersion", in.toolVersion(), 32, errors);
		if (in.maxVus() != null && in.maxVus() <= 0) {
			errors.add("maxVus must be positive");
		}
		if (in.labels() != null) {
			if (!in.labels().isObject()) {
				errors.add("labels must be an object");
			}
			errors.addAll(SecretScanner.scan(in.labels()));
		}
		ValidationException.throwIfAny(errors);
		Worker w = workers.register(in);
		LOG.info("worker registered name={} kind={} host={} maxVus={}", w.name(), w.kind().value(), w.host(),
				w.maxVus());
		return w;
	}

	public Worker heartbeat(UUID id, Heartbeat in) {
		boolean healthy = in == null || in.healthy() == null || in.healthy();
		var health = in == null ? null : in.health();
		if (health != null) {
			if (!health.isObject()) {
				throw new ValidationException("health must be an object");
			}
			ValidationException.throwIfAny(SecretScanner.scan(health));
		}
		Worker w = workers.heartbeat(id, healthy, health)
				.orElseThrow(() -> new NotFoundException("worker " + id + " not found; register first"));
		if (!healthy) {
			LOG.warn("worker reported unhealthy name={} health={}", w.name(), health);
		}
		return w;
	}

	public void delete(UUID id) {
		get(id);
		if (workers.deleteOffline(id) == 0) {
			throw new ConflictException("only offline workers without run history can be deleted");
		}
	}

	/**
	 * Marks workers with a stale heartbeat offline and fails their active assignments, so a lost load generator
	 * is visible on the run instead of silently lowering the applied load.
	 */
	public int markStaleWorkers() {
		List<UUID> stale = workers.markStaleOffline(properties.heartbeatTimeoutSeconds());
		if (!stale.isEmpty()) {
			List<UUID> affectedRuns = runs.failAssignmentsOf(stale);
			LOG.warn("workers went offline (no heartbeat for {}s) workers={} affectedRuns={}",
					properties.heartbeatTimeoutSeconds(), stale, affectedRuns);
			affectedRuns.stream().distinct().forEach(runService::completeIfAllWorkersDone);
		}
		return stale.size();
	}
}
