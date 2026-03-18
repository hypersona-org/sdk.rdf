package org.hypersona.sdk.rdf.quarkus;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RdfBodyExceptionTest {

	@Test
	void constructsWithMessageAndCause() {
		var cause = new RuntimeException("root cause");
		var exception = new RdfBodyException("parse failed", cause);

		assertThat(exception.getMessage()).isEqualTo("parse failed");
		assertThat(exception.getCause()).isSameAs(cause);
	}

	@Test
	void constructsWithMessageOnly() {
		var exception = new RdfBodyException("write failed");

		assertThat(exception.getMessage()).isEqualTo("write failed");
		assertThat(exception.getCause()).isNull();
	}
}
