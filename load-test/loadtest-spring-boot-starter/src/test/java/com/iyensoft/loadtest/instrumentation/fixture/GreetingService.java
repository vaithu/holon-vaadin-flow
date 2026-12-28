package com.iyensoft.loadtest.instrumentation.fixture;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GreetingService {

	@Transactional
	public String greet(String name) {
		return "hello " + name;
	}

	public void fail() {
		throw new IllegalArgumentException("no");
	}
}
