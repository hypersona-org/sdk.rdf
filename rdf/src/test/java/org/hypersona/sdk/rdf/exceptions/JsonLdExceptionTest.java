package org.hypersona.sdk.rdf.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JsonLdExceptionTest {

	@Test
	void messageOnlyConstructor() {
		var exception = new JsonLdException("test message");

		assertThat(exception)
				.hasMessage("test message")
				.hasNoCause();
	}

	@Test
	void messageAndCauseConstructor() {
		var cause = new RuntimeException("root cause");

		var exception = new JsonLdException("wrapper message", cause);

		assertThat(exception)
				.hasMessage("wrapper message")
				.hasCause(cause);
	}
}
