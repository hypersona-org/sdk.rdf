package org.hypersona.sdk.rdf.generator;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.json.Json;
import java.util.List;

import org.junit.jupiter.api.Test;

class JsonSchemaTest {

	@Test
	void shouldLeaveOutEmptyStringsAndEmptyLists() {
		// given
		var schema = JsonSchema.builder().title("").type("object").required(List.of()).build();

		// when
		var json = schema.toJson();

		// then
		assertThat(json).containsOnlyKeys("type");
	}

	@Test
	void shouldWriteNonEmptyStringsAndLists() {
		// given
		var schema = JsonSchema.builder().title("Todo").required(List.of("name")).build();

		// when
		var json = schema.toJson();

		// then
		assertThat(json).containsEntry("title", Json.createValue("Todo"))
				.containsKey("required");
		assertThat(json.getJsonArray("required").getString(0)).isEqualTo("name");
	}
}
