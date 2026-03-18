# Performance Testing

The SDK includes performance tests for profiling JSON-LD operations, which are the most computationally expensive operations in the library. These tests are disabled by default and gated behind an environment variable.

## Running Performance Tests

Set the `PROFILING_ENABLED` environment variable to `true`:

```bash
PROFILING_ENABLED=true ./gradlew :rdf:test --tests "org.hypersona.sdk.rdf.jsonld.PerformanceTest"
```

## Test Structure

[`PerformanceTest`](../rdf/src/test/java/org/hypersona/sdk/rdf/jsonld/PerformanceTest.java) contains nested test classes organized by functionality:

### Titanium.Framing

Measures JSON-LD framing performance using a ~295 KB expanded JSON-LD document ([`large.jsonld`](../rdf/src/test/resources/data/large.jsonld)) against a frame ([`frame-1.jsonld`](../rdf/src/test/resources/data/frame-1.jsonld)):

| Test | Iterations | What it measures |
|------|-----------|-----------------|
| `timeFramingOfLargeObject` | 50 | Direct `JsonLd.frame()` via Titanium |
| `timeFramingOfLargeObjectUsingRdfToJsonLdConverter` | 50 | Full round-trip: RDF dataset → RDF4J Model → `RdfToJsonLdConverter.convert()` |

After all iterations, the total and average elapsed times are logged.

### Titanium.ExpandedFraming

Measures framing performance when starting from pre-expanded JSON-LD, using [`ExpandedDocumentFramer`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/ExpandedDocumentFramer.java):

| Test | Iterations | What it measures |
|------|-----------|-----------------|
| `timeFramingOfExpandedObject` | 50 | `ExpandedDocumentFramer.frame()` on pre-expanded input |

This tests the optimization path that skips the expansion step, which can save ~50% of framing time for large documents.

### Titanium (root level)

| Test | Iterations | What it measures |
|------|-----------|-----------------|
| `timeCompactingOfLargeObject` | 5 | `JsonLd.compact()` with W3C Verifiable Credentials and Ed25519 contexts |

## WhitelistDocumentLoader Benchmark

[`WhitelistDocumentLoaderTest.Benchmark`](../rdf/src/test/java/org/hypersona/sdk/rdf/jsonld/WhitelistDocumentLoaderTest.java) measures regex pattern matching throughput:

- 1000 iterations against 100 URL patterns
- Validates that the whitelist check does not become a bottleneck at scale

This test runs as part of the normal test suite (not gated behind `PROFILING_ENABLED`).

## Profiling Workflow

1. Start the performance tests with `PROFILING_ENABLED=true`
2. When prompted, attach your profiler to the JVM process
3. Press Enter to begin the measured iterations
4. Review timing output in the test logs and profiler results

### Recommended Profilers

- **async-profiler** — low-overhead CPU and allocation profiling
- **VisualVM** — visual profiling with CPU sampling and memory analysis
- **JDK Flight Recorder (JFR)** — production-safe profiling built into the JDK:
  ```bash
  PROFILING_ENABLED=true ./gradlew :rdf:test --tests "org.hypersona.sdk.rdf.jsonld.PerformanceTest" \
    -Djdk.attach.allowAttachSelf=true
  ```

## Timing Infrastructure

The tests use a simple `System.currentTimeMillis()`-based timing approach with:

- `time(msg, runnable)` — measures and logs execution time, returns elapsed milliseconds
- `timeGet(msg, supplier)` — measures and logs execution time, returns the supplier's result

Each operation logs `[START]` and `[END]` markers with elapsed time in milliseconds.