package org.hypersona.sdk.rdf.jsonld;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.apicatalog.rdf.model.RdfDataset;
import com.apicatalog.rdf.primitive.flow.QuadAcceptor;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;
import java.io.IOException;
import java.util.Optional;

import org.assertj.core.api.SoftAssertionsProvider.ThrowingRunnable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.condition.EnabledIf;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.HttpLoader;

import org.hypersona.sdk.rdf.utils.RdfUtils;
import jakarta.json.Json;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@EnabledIf(value = "profilingEnabled")
class PerformanceTest {
	
	private static void waitForProfiler() throws IOException {
		System.out.println("Attach your profiler and dress enter to continue...");
		System.in.read();
	}
	
	public static boolean profilingEnabled() {
		return Optional.ofNullable(System.getenv("PROFILING_ENABLED"))
				.map(Boolean::parseBoolean)
				.filter(Boolean.TRUE::equals)
				.orElse(false);
	}
	
	@Nested
	class Titanium {
		
		public static final int numIterations = 50;
	
		private static JsonDocument largeDocument;
		private static JsonDocument frame;
		private static DocumentLoader loader;
		
		@BeforeAll
		static void loadObjects() throws Exception {
			loader = new CachingDocumentLoader(HttpLoader.defaultInstance());
			largeDocument = parseResource("/data/large.jsonld");
			frame = parseResource("/data/frame-1.jsonld");
			// Warm up document loader
			JsonLd.frame(largeDocument, frame)
				.loader(loader)
				.get();
		}
		
		private static JsonDocument parseResource(String path) throws Exception {
			return timeGet("Parsing document %s".formatted(path), () -> {
				try (var is = PerformanceTest.class.getResourceAsStream(path)) {
					assertNotNull(is);
					return JsonDocument.of(is);
				}
			});
		}
		
		@Nested
		class Framing {

			private static RdfDataset rdf;
			private static long totalElapsed;

			@BeforeAll
			static void prepare() throws Exception {
				rdf = timeGet("Converting to RDF", () -> {
					var rdf = new OrderedQuadDataset();
					var e = JsonLd.toRdf(largeDocument).loader(loader);
					e.provide(new QuadAcceptor(rdf));
					return rdf;
				});
				waitForProfiler();
			}
	
			@RepeatedTest(numIterations)
			void timeFramingOfLargeObject() throws Exception {
				time("Framing a large structure", () -> {
					var framed = JsonLd
							.frame(largeDocument, frame)
							.loader(loader)
							.get();
					assertNotNull(framed);
				});
			}
			
			@RepeatedTest(numIterations)
			void timeFramingOfLargeObjectUsingRdfToJsonLdConverter(RepetitionInfo ri) throws Exception {
				log.info("*** Converting and framing a large dataset, iteration {}/{} ***", ri.getCurrentRepetition(), ri.getTotalRepetitions());
				var start = System.currentTimeMillis();
				var model = timeGet("From dataset to model", () -> RdfUtils.toModel(rdf));
				var converter = new RdfToJsonLdConverter(loader);
				var framed = timeGet("Framing the model of %d statements".formatted(model.size()), () -> converter.convert(model, frame.getJsonContent().get()));
				assertNotNull(framed);
				totalElapsed += System.currentTimeMillis() - start;
			}
			
			@AfterAll
			static void printResults() {
				log.info("Total elapsed time: {} ms, avg. time per iteration: {} ms", totalElapsed, (double)totalElapsed/numIterations);
			}
		}
		
		/**
		 * Performance tests the ExpandedDocumentFramer, that starts from an expanded document
		 * to see how fast framing then works.
		 */
		@Nested
		class ExpandedFraming {

			private static ExpandedDocument expandedInput;
			private static ExpandedDocument expandedFrame;
			private static RdfDataset rdf;
			private static long totalElapsed;
			
			@BeforeAll
			static void prepare() throws Exception {
				expandedFrame = new ExpandedDocument(frame, JsonLd.expand(frame).get());

				var ds = new OrderedQuadDataset();
				var c = JsonLd.toRdf(largeDocument).loader(loader);
				c.provide(new QuadAcceptor(ds));
				rdf = ds;

				var converter = new RdfToJsonLdConverter(loader);
				expandedInput = new ExpandedDocument(largeDocument, converter.expanded(rdf));
				waitForProfiler();
			}
			
			@RepeatedTest(numIterations)
			void timeFramingOfExpandedObject() throws Exception {
				totalElapsed += time("Framing a large pre-expanded structure", () -> {
					var options = new com.apicatalog.jsonld.JsonLdOptions();
					options.setDocumentLoader(loader);
					var framed = new ExpandedDocumentFramer(expandedInput, expandedFrame, options)
							.frame();
					assertNotNull(framed);
				});
			}
			
			@AfterAll
			static void printResults() {
				log.info("Total elapsed time: {} ms, avg. time per iteration: {} ms", totalElapsed, (double)totalElapsed/numIterations);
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
				var compacted = JsonLd
						.compact(largeDocument, JsonDocument.of(ctx))
						.loader(loader)
						.get();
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
