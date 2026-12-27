package org.hypersona.sdk.rdf.jsonld;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.util.Optional;

import org.assertj.core.api.SoftAssertionsProvider.ThrowingRunnable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.condition.EnabledIf;

import com.apicatalog.jsonld.Document;
import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.loader.DocumentLoader;

import org.eclipse.rdf4j.model.Model;
import jakarta.json.Json;
import jakarta.json.JsonStructure;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@EnabledIf(value = "profilingEnabled")
class PerformanceTest {
	
	public static boolean profilingEnabled() {
		return Optional.ofNullable(System.getenv("PROFILING_ENABLED"))
				.map(Boolean::parseBoolean)
				.filter(Boolean.TRUE::equals)
				.orElse(false);
	}
	
	@Nested
	class Titanium {
		
		public static final int NUM_ITERATIONS = 50;
	
		private static Document largeDocument;
		private static Document frame;
		private static DocumentLoader loader;
		
		@BeforeAll
		static void loadObjects() throws Exception {
			loader = new CachingDocumentLoader(new VerboseErrorDocumentLoader());
			largeDocument = parseResource("/data/large.jsonld");
			frame = parseResource("/data/frame-1.jsonld");
			// Warm up document loader
			JsonLd.frame(largeDocument, frame, JsonLdToRdfConverter.options(loader));
		}
		
		private static Document parseResource(String path) throws Exception {
			return timeGet("Parsing document %s".formatted(path), () -> {
				try (var is = PerformanceTest.class.getResourceAsStream(path)) {
					assertNotNull(is);
					return JsonLdDocuments.read(is);
				}
			});
		}
		
		@Nested
		class Framing {

			private static Model rdf;
			private static long totalElapsed;

			@BeforeAll
			static void prepare() throws Exception {
				rdf = timeGet("Converting to RDF", () -> new JsonLdToRdfConverter(loader)
						.toRdf4jModel(JsonLdDocuments.toJson(largeDocument.content()).toString()));
			}
	
			@RepeatedTest(NUM_ITERATIONS)
			void timeFramingOfLargeObject() throws Exception {
				time("Framing a large structure", () -> {
					var framed = JsonLd.frame(largeDocument, frame, JsonLdToRdfConverter.options(loader));
					assertNotNull(framed);
				});
			}
			
			@RepeatedTest(NUM_ITERATIONS)
			void timeFramingOfLargeObjectUsingRdfToJsonLdConverter(RepetitionInfo ri) throws Exception {
				log.info("*** Converting and framing a large dataset, iteration {}/{} ***", ri.getCurrentRepetition(), ri.getTotalRepetitions());
				var start = System.currentTimeMillis();
				var converter = new RdfToJsonLdConverter(loader);
				var framed = timeGet("Framing the model of %d statements".formatted(rdf.size()), () -> converter.convert(rdf, (JsonStructure) JsonLdDocuments.toJson(frame.content())));
				assertNotNull(framed);
				totalElapsed += System.currentTimeMillis() - start;
			}
			
			@AfterAll
			static void printResults() {
				log.info("Total elapsed time: {} ms, avg. time per iteration: {} ms", totalElapsed, (double)totalElapsed/NUM_ITERATIONS);
			}
		}
		
		@RepeatedTest(5)
		void timeCompactingOfLargeObject() throws Exception {
			var ctx = Json.createObjectBuilder()
					.add("@context", Json.createArrayBuilder()
							.add("https://www.w3.org/2018/credentials/v1")
							.add("https://w3id.org/security/suites/ed25519-2020/v1"))
					.build();
			time("Compacting a large structure", () -> {
				var compacted = JsonLd.compact(largeDocument, JsonLdDocuments.of(ctx), JsonLdToRdfConverter.options(loader));
				assertNotNull(compacted);
			});
		}
	}
	
	private static long time(String msg, ThrowingRunnable tr) throws Exception {
		return timeGet(msg, () -> {
			var start = System.currentTimeMillis();
			tr.run();
			return System.currentTimeMillis() - start;
		});
	}
	
	private static <T> T timeGet(String msg, ThrowingSupplier<T> ts) throws Exception {
		var start = System.currentTimeMillis();
		log.info("[START] {}", msg);
		try {
			return ts.get();
		}
		finally {
			var elapsed = System.currentTimeMillis() - start;
			log.info("[END] {} - elapsed: {} ms", msg, elapsed);
		}
	}

	@FunctionalInterface
	private interface ThrowingSupplier<T> {
		T get() throws Exception;
	}
}
