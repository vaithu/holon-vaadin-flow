package com.iyensoft.loadtest.controlplane.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.iyensoft.loadtest.controlplane.domain.Worker;
import com.iyensoft.loadtest.controlplane.service.Assignment;
import com.iyensoft.loadtest.controlplane.service.Heartbeat;
import com.iyensoft.loadtest.controlplane.service.RunService;
import com.iyensoft.loadtest.controlplane.service.WorkerRegistration;
import com.iyensoft.loadtest.controlplane.service.WorkerService;

@RestController
@RequestMapping("/api/v1/workers")
class WorkerController {

	private final WorkerService workers;
	private final RunService runs;

	WorkerController(WorkerService workers, RunService runs) {
		this.workers = workers;
		this.runs = runs;
	}

	@GetMapping
	List<Worker> list() {
		return workers.list();
	}

	@PostMapping("/register")
	Worker register(@RequestBody WorkerRegistration in) {
		return workers.register(in);
	}

	@GetMapping("/{id}")
	Worker get(@PathVariable("id") UUID id) {
		return workers.get(id);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable("id") UUID id) {
		workers.delete(id);
	}

	@PostMapping("/{id}/heartbeat")
	Worker heartbeat(@PathVariable("id") UUID id, @RequestBody(required = false) Heartbeat in) {
		return workers.heartbeat(id, in);
	}

	@GetMapping("/{id}/assignments")
	List<Assignment> assignments(@PathVariable("id") UUID id) {
		workers.get(id);
		return runs.assignments(id);
	}
}
