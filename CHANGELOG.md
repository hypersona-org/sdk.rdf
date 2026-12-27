# Changelog

## [5.0.1](https://github.com/hypersona-org/sdk.rdf/compare/v5.0.0...v5.0.1) (2026-12-27)


### Bug Fixes

* **rdf:** keep all digits of a number in a JSON literal (THU-1335) ([#207](https://github.com/hypersona-org/sdk.rdf/issues/207)) ([c5a3033](https://github.com/hypersona-org/sdk.rdf/commit/c5a3033c0f578693e55b4f34a813d3ab94ce788c))

## [5.0.0](https://github.com/hypersona-org/sdk.rdf/compare/v4.9.0...v5.0.0) (2026-12-27)


### ⚠ BREAKING CHANGES

* move to Titanium JSON-LD 2 ([#203](https://github.com/hypersona-org/sdk.rdf/issues/203))

### Features

* move to Titanium JSON-LD 2 ([#203](https://github.com/hypersona-org/sdk.rdf/issues/203)) ([ea9fa00](https://github.com/hypersona-org/sdk.rdf/commit/ea9fa00071d7b79774b5fcecf66ffef7412589e9))

## [4.9.0](https://github.com/hypersona-org/sdk.rdf/compare/v4.8.1...v4.9.0) (2026-12-26)


### Features

* **generator:** read hsd:minLength and hsd:searchable ([#200](https://github.com/hypersona-org/sdk.rdf/issues/200)) ([a355cae](https://github.com/hypersona-org/sdk.rdf/commit/a355cae3129b9d7da492b5c55b66e29d9221d007))

## [4.8.1](https://github.com/hypersona-org/sdk.rdf/compare/v4.8.0...v4.8.1) (2026-12-23)


### Bug Fixes

* **generator:** let generateRdfInterfaces run under the configuration cache ([#197](https://github.com/hypersona-org/sdk.rdf/issues/197)) ([ea06b22](https://github.com/hypersona-org/sdk.rdf/commit/ea06b22c6ad7834593d4c77363465a13f0057909))


### Performance Improvements

* read shared parts of a model and an ontology once ([#199](https://github.com/hypersona-org/sdk.rdf/issues/199)) ([bca9683](https://github.com/hypersona-org/sdk.rdf/commit/bca96838db0b1c28655d76edb2ea1bf5e92ff229))

## [4.8.0](https://github.com/hypersona-org/sdk.rdf/compare/v4.7.1...v4.8.0) (2026-12-22)


### Features

* **rdf:** show each statement of a JSON-LD document to a callback ([#195](https://github.com/hypersona-org/sdk.rdf/issues/195)) ([57df64c](https://github.com/hypersona-org/sdk.rdf/commit/57df64c596b117fc64297f3b4776baa8225e41be))

## [4.7.1](https://github.com/thundr-be/sdk.rdf/compare/v4.7.0...v4.7.1) (2026-12-18)


### Bug Fixes

* **generator:** SHACL file names compared ignoring case ([#187](https://github.com/thundr-be/sdk.rdf/issues/187)) ([ceeeb2d](https://github.com/thundr-be/sdk.rdf/commit/ceeeb2d520460b614b5cd1cc21d25918a0073fb6))

## [4.7.0](https://github.com/thundr-be/sdk.rdf/compare/v4.6.0...v4.7.0) (2026-12-18)


### Features

* **generator:** hsd:class says what a link points to ([#183](https://github.com/thundr-be/sdk.rdf/issues/183)) ([8fac1e2](https://github.com/thundr-be/sdk.rdf/commit/8fac1e2a242aaddad65313149caae883d1d25c88))
* **generator:** SHACL shapes from hsd shapes ([#185](https://github.com/thundr-be/sdk.rdf/issues/185)) ([7dfebe6](https://github.com/thundr-be/sdk.rdf/commit/7dfebe606a1551fa70177d943c82912ba3f1a670))


### Bug Fixes

* **generator:** escape link-class Javadoc, check every SHACL file name first ([#186](https://github.com/thundr-be/sdk.rdf/issues/186)) ([55334f8](https://github.com/thundr-be/sdk.rdf/commit/55334f815072c703d75265d2a04a387d69e8bc19))

## [4.6.0](https://github.com/thundr-be/sdk.rdf/compare/v4.5.0...v4.6.0) (2026-12-17)


### Features

* **generator:** let a property hold any RDF value (hsd:anyValue) ([#181](https://github.com/thundr-be/sdk.rdf/issues/181)) ([3b2b0ce](https://github.com/thundr-be/sdk.rdf/commit/3b2b0cee4d2700d42cb67602b822a7ea3ade3a69))

## [4.5.0](https://github.com/thundr-be/sdk.rdf/compare/v4.4.0...v4.5.0) (2026-12-16)


### Features

* **quarkus:** read configuration under rdf.* with a fallback for quarkus.rdf.* ([#179](https://github.com/thundr-be/sdk.rdf/issues/179)) ([b928b9a](https://github.com/thundr-be/sdk.rdf/commit/b928b9a8917f765b5be0089751bb1c5097be6fd6))

## [4.4.0](https://github.com/thundr-be/sdk.rdf/compare/v4.3.2...v4.4.0) (2026-12-15)


### Features

* **generator:** support JSON literals (rdf:JSON, "[@type](https://github.com/type)": "[@json](https://github.com/json)") ([#177](https://github.com/thundr-be/sdk.rdf/issues/177)) ([566e74d](https://github.com/thundr-be/sdk.rdf/commit/566e74dbf2da9d7f40455bb6c8db951e443bead0))

## [4.3.2](https://github.com/thundr-be/sdk.rdf/compare/v4.3.1...v4.3.2) (2026-12-15)


### Bug Fixes

* **generator:** define untyped nested shapes' terms and clear stale generated files ([#175](https://github.com/thundr-be/sdk.rdf/issues/175)) ([0f57736](https://github.com/thundr-be/sdk.rdf/commit/0f57736e6fcac0168c912fe1073f2ba35ee0d666))

## [4.3.1](https://github.com/thundr-be/sdk.rdf/compare/v4.3.0...v4.3.1) (2026-12-02)


### Bug Fixes

* **rdf-generator:** accept a relative [@id](https://github.com/id) in generated JSON Schemas ([#164](https://github.com/thundr-be/sdk.rdf/issues/164)) ([f3ea26a](https://github.com/thundr-be/sdk.rdf/commit/f3ea26a28e7a3a6ef5aed5676249d903b57f6b3d))

## [4.3.0](https://github.com/thundr-be/sdk.rdf/compare/v4.2.1...v4.3.0) (2026-11-23)


### Features

* **generator:** read hsd:icon on shapes and packages ([#159](https://github.com/thundr-be/sdk.rdf/issues/159)) ([a264c67](https://github.com/thundr-be/sdk.rdf/commit/a264c674c9c62278a01552842a274a4e1dfd40e7))

## [4.2.1](https://github.com/thundr-be/sdk.rdf/compare/v4.2.0...v4.2.1) (2026-11-14)


### Bug Fixes

* refuse a null media type in toRdfFormat and trim enum names without alternation ([#144](https://github.com/thundr-be/sdk.rdf/issues/144)) ([19e9e4f](https://github.com/thundr-be/sdk.rdf/commit/19e9e4fd702827523c8ee248a48a4a1adcbf6fcb))

## [4.2.0](https://github.com/thundr-be/sdk.rdf/compare/v4.1.0...v4.2.0) (2026-11-13)


### Features

* **rdf:** build the container resource alongside a new shape resource ([#133](https://github.com/thundr-be/sdk.rdf/issues/133)) ([df90566](https://github.com/thundr-be/sdk.rdf/commit/df90566a180730695e1864db6a989b364c288eb7))

## [4.1.0](https://github.com/thundr-be/sdk.rdf/compare/v4.0.1...v4.1.0) (2026-11-06)


### Features

* **rdf:** write profile IRIs as document [@context](https://github.com/context) ([#124](https://github.com/thundr-be/sdk.rdf/issues/124)) ([16d61de](https://github.com/thundr-be/sdk.rdf/commit/16d61de2995d4fa43cc0976af6556cde530fd101))

## [4.0.1](https://github.com/thundr-be/sdk.rdf/compare/v4.0.0...v4.0.1) (2026-11-06)


### Performance Improvements

* **jsonld:** convert JSON-LD to RDF in linear time ([#121](https://github.com/thundr-be/sdk.rdf/issues/121)) ([38c69ee](https://github.com/thundr-be/sdk.rdf/commit/38c69ee5cb2bee5c1d41232e0b93409207f30870))

## [4.0.0](https://github.com/thundr-be/sdk.rdf/compare/v3.6.0...v4.0.0) (2026-11-03)


### ⚠ BREAKING CHANGES

* **rdf-generator:** framing with generated contexts changes the JSON that existing users of Path-generated contexts receive. Enumeration values frame as member short names instead of member IRIs. A multi-valued property (`@container` `@set`) frames a single value as a one-item array. Nested objects use their shape's short keys. Datatypes that Titanium does not frame natively (such as xsd:decimal, xsd:date, xsd:nonNegativeInteger and xsd:unsignedLong) are coerced, so plain JSON strings parse to typed literals and those literals frame as strings. Generated schemas change to match: xsd:integer and xsd:long are bounded to the xsd:long range, xsd:double and xsd:float are numbers, integer subtypes accept an integer or its lexical form, xsd:dateTime carries an RFC 3339 pattern that leaves out the -00:00 offset, and an enumeration without members is "not": {}. ShapeValidator accepts a literal only if framing it with native types yields JSON the schema accepts, so it rejects some valid XSD literals: xsd:boolean "1" and "0", xsd:dateTime without a time zone or with the -00:00 offset, xsd:integer beyond the xsd:long range, INF and NaN, and native integers with surrounding whitespace. JsonSchema.getMinimum() and JsonSchemaBuilder.minimum() changed from Integer to BigInteger. JsonSchema no longer carries Jackson annotations, so serializing it with an ObjectMapper yields bean property names such as schemaUri and constValue, with nulls, instead of JSON Schema keywords; use the output of JsonSchemaGenerator. Shapes that OntologyParser returns are no longer RDF proxies, so RdfProxy.fromProxy(shape) returns empty for them. The release also adds public API that can break exhaustive switches and record deconstruction: in-memory contexts() and schemas() with the JsonSchemaGenerator.Bundling enum, ShapeValidator, LiteralDatatype with rejection(Literal) and LiteralDatatype.Rejection, JsonSchema.getNot() and JsonSchemaBuilder.not(), the ErrorKind constants CARDINALITY, DATATYPE, NOT_IN_ENUMERATION and NOT_AN_IRI, and the ValidationError fields property, focus and value.

### Features

* **rdf-generator:** make hsd artefacts usable at runtime ([#118](https://github.com/thundr-be/sdk.rdf/issues/118)) ([1d5d76d](https://github.com/thundr-be/sdk.rdf/commit/1d5d76d104935c1ce2fde948dbb5eef343d295c5))
* **rdf-generator:** Path-generated contexts coerce non-native datatypes, map enumerations with [@vocab](https://github.com/vocab) and member short names, and define nested shapes' terms ([1d5d76d](https://github.com/thundr-be/sdk.rdf/commit/1d5d76d104935c1ce2fde948dbb5eef343d295c5))

## [3.6.0](https://github.com/thundr-be/sdk.rdf/compare/v3.5.0...v3.6.0) (2026-10-12)


### Features

* add hsd:Package vocabulary and parse-model support (THU-213) ([#101](https://github.com/thundr-be/sdk.rdf/issues/101)) ([670a880](https://github.com/thundr-be/sdk.rdf/commit/670a880a4a28f0e6a5bacf7b1d0a419941f0821c))
* **proxy:** @Id methods return URI instead of String ([#92](https://github.com/thundr-be/sdk.rdf/issues/92)) ([661d181](https://github.com/thundr-be/sdk.rdf/commit/661d18192436e74860e5a10ed3f74b2cc78e9e12))
* **proxy:** add RdfProxy.asStream for multi-instance reads ([#100](https://github.com/thundr-be/sdk.rdf/issues/100)) ([d990c4a](https://github.com/thundr-be/sdk.rdf/commit/d990c4aff52d3ab4462967321f6577d42a8c8450))
* **rdf-generator:** emit JSON Schemas for HSD shapes ([#91](https://github.com/thundr-be/sdk.rdf/issues/91)) ([e764393](https://github.com/thundr-be/sdk.rdf/commit/e7643936d28161748dd896b3c6a9bad03e577203))
* **rdf:** support xs:nonNegativeInteger with explicit @Predicate datatype ([#83](https://github.com/thundr-be/sdk.rdf/issues/83)) ([d393799](https://github.com/thundr-be/sdk.rdf/commit/d393799cc4212768f97b72eb8c9e9341353209da))

## [3.5.0](https://github.com/thundr-be/sdk.rdf/compare/v3.4.0...v3.5.0) (2026-04-27)


### Features

* **generator:** hoist @Id getId() to sealed union interface ([#80](https://github.com/thundr-be/sdk.rdf/issues/80)) ([86f4f51](https://github.com/thundr-be/sdk.rdf/commit/86f4f5115d5c813bf828f206087439443ede85ba))

## [3.4.0](https://github.com/thundr-be/sdk.rdf/compare/v3.3.2...v3.4.0) (2026-04-27)


### Features

* **generator:** sealed-interface unions for hsd:oneOf properties ([#75](https://github.com/thundr-be/sdk.rdf/issues/75)) ([ccdfc71](https://github.com/thundr-be/sdk.rdf/commit/ccdfc71601e7021bebf5090500a8b71aafa9944c))

## [3.3.2](https://github.com/thundr-be/sdk.rdf/compare/v3.3.1...v3.3.2) (2026-04-23)


### Bug Fixes

* **quarkus-rest:** ship Jandex index so @ConfigMapping is discovered at build time ([32987f8](https://github.com/thundr-be/sdk.rdf/commit/32987f83f156e5db09c483a6ddcbeb1e90938927))

## [3.3.1](https://github.com/thundr-be/sdk.rdf/compare/v3.3.0...v3.3.1) (2026-04-23)


### Bug Fixes

* **quarkus-rest:** register RdfQuarkusConfig via SmallRyeConfigBuilderCustomizer ([b715961](https://github.com/thundr-be/sdk.rdf/commit/b7159617fa0a9a26fc2705ef602a78848779c3df))

## [3.3.0](https://github.com/thundr-be/sdk.rdf/compare/v3.2.0...v3.3.0) (2026-04-23)


### Features

* **quarkus-rest:** JSON-LD media type aliases via quarkus.rdf.json-ld-aliases config ([#70](https://github.com/thundr-be/sdk.rdf/issues/70)) ([57de726](https://github.com/thundr-be/sdk.rdf/commit/57de726f5ca0d8ca8c1bd6cddabf1c3c736613e6))

## [3.2.0](https://github.com/thundr-be/sdk.rdf/compare/v3.1.0...v3.2.0) (2026-04-22)


### Features

* **quarkus-rest:** add optional application/json to return JSON-LD ([#68](https://github.com/thundr-be/sdk.rdf/issues/68)) ([003251a](https://github.com/thundr-be/sdk.rdf/commit/003251ac6952f0d712e18cb186fbdc124aab1b50))

## [3.1.0](https://github.com/thundr-be/sdk.rdf/compare/v3.0.1...v3.1.0) (2026-04-21)


### Features

* **validation:** ValidationResult data model for @Rdf proxy validation ([#64](https://github.com/thundr-be/sdk.rdf/issues/64)) ([70776a0](https://github.com/thundr-be/sdk.rdf/commit/70776a093ca5264a646118372b111fd6825e3323))

## [3.0.1](https://github.com/thundr-be/sdk.rdf/compare/v3.0.0...v3.0.1) (2026-04-10)


### Bug Fixes

* update signature of ResourceDocumentLoader.fromClasspath ([7d03648](https://github.com/thundr-be/sdk.rdf/commit/7d036489ce6217f2ac930396103334d323b8050c))

## [3.0.0](https://github.com/thundr-be/sdk.rdf/compare/v2.1.2...v3.0.0) (2026-04-10)


### ⚠ BREAKING CHANGES

* **generator:** hsd:enumeration-backed getters previously returned java.net.URI and now return the generated enum type. Consumers relying on the old URI type must migrate to the generated enum.
* import statements must be updated from org.hypersona.sdk.rdf.proxy.annotations.* to org.hypersona.sdk.rdf.annotation.*

### Features

* **generator:** add generateSetters DSL flag ([#52](https://github.com/thundr-be/sdk.rdf/issues/52)) ([1ca7225](https://github.com/thundr-be/sdk.rdf/commit/1ca72251fde873c60472dcb0b7dd5106bd9b553d))
* **generator:** emit @RdfEnum Java enums for hsd:Enumeration resources ([#57](https://github.com/thundr-be/sdk.rdf/issues/57)) ([e07347c](https://github.com/thundr-be/sdk.rdf/commit/e07347c9624d60b37b1cf9f97c930d613a07cac6))
* SDK improvements — annotation package, ResourceDocumentLoader API, BOM, Quarkus CDI extension ([#53](https://github.com/thundr-be/sdk.rdf/issues/53)) ([6b0a338](https://github.com/thundr-be/sdk.rdf/commit/6b0a3380f72e0e46988a01c11aef01817a180aff))


### Bug Fixes

* **jsonld:** ResourceDocumentLoader uses caller's ClassLoader, not SDK's ([304dfb3](https://github.com/thundr-be/sdk.rdf/commit/304dfb3ec7ad159801ae96d2063bf4f1042c923e))

## [2.1.2](https://github.com/thundr-be/sdk.rdf/compare/v2.1.1...v2.1.2) (2026-04-08)


### Bug Fixes

* walk interface hierarchy to detect inherited @RdfProxy annotation ([ff00f35](https://github.com/thundr-be/sdk.rdf/commit/ff00f3571a9955c4fb9d35563647aa94973c2ae8))

## [2.1.1](https://github.com/thundr-be/sdk.rdf/compare/v2.1.0...v2.1.1) (2026-04-08)


### Bug Fixes

* use interface classloader for proxy creation to support Quarkus ([079d88b](https://github.com/thundr-be/sdk.rdf/commit/079d88bc65a6bfe95bce99ec5f1b03308a246eda))

## [2.1.0](https://github.com/thundr-be/sdk.rdf/compare/v2.0.0...v2.1.0) (2026-04-08)


### Features

* add skill for thundr hub ([4dbbe95](https://github.com/thundr-be/sdk.rdf/commit/4dbbe95a3f4a45967d38292e215a8395270b7a5e))


### Bug Fixes

* propagate root project version to subprojects ([47009f1](https://github.com/thundr-be/sdk.rdf/commit/47009f1f4508a46c785dcc0f4520c32430de66a8))

## [2.0.0](https://github.com/thundr-be/sdk.rdf/compare/v1.2.0...v2.0.0) (2026-03-23)


### ⚠ BREAKING CHANGES

* Rename RdfReader to RdfProxy and introduce RdfProxy.create() factories and named graph context for empty-model proxy construction
* rename JsonLdConverter to JsonLdToRdfConverter for clarity ([#37](https://github.com/thundr-be/sdk.rdf/issues/37))

### Features

* add boolean type support to RDF reader and generator ([#30](https://github.com/thundr-be/sdk.rdf/issues/30)) ([f1fa5a7](https://github.com/thundr-be/sdk.rdf/commit/f1fa5a78667419f0911400479e5847d85b9469c8))
* add Quarkus REST integration for RDF serialization ([62c8d8a](https://github.com/thundr-be/sdk.rdf/commit/62c8d8a4a32d70ee610af44a6d6c6555572a0d7a))
* add RDF POJO generator with Gradle plugin integration ([#28](https://github.com/thundr-be/sdk.rdf/issues/28)) ([10ed3f3](https://github.com/thundr-be/sdk.rdf/commit/10ed3f31a8e2d87e00a19711228ef4885a9cd703))
* add support for IRI, URI, and Enum types in RDF reader ([d4a6fb6](https://github.com/thundr-be/sdk.rdf/commit/d4a6fb6bd9671481b7b795d998ca18f426826107))
* include shape type in JSON-LD context generation ([1aacf6a](https://github.com/thundr-be/sdk.rdf/commit/1aacf6aa8b54c5ead07f2ad407afa9a393bbcca8))
* rename JsonLdConverter to JsonLdToRdfConverter for clarity ([#37](https://github.com/thundr-be/sdk.rdf/issues/37)) ([25a688f](https://github.com/thundr-be/sdk.rdf/commit/25a688f9f577622af9c1ba347a9ffbe7f955d8dc))
* Rename RdfReader to RdfProxy and introduce RdfProxy.create() factories and named graph context for empty-model proxy construction ([037c5b1](https://github.com/thundr-be/sdk.rdf/commit/037c5b12738923356ede7b98c41c4c94dfc8f64e))
* support explicit named graph references in RDF predicate resolution ([59736c9](https://github.com/thundr-be/sdk.rdf/commit/59736c9023463f2d8fc1ab38f3f346ff952021e2))


### Bug Fixes

* cleanup of test contexts and cases ([73c5e77](https://github.com/thundr-be/sdk.rdf/commit/73c5e771abcf52d649fdb1cbaaaf8caf7adcf325))
* remove legacy junit dependencies ([#38](https://github.com/thundr-be/sdk.rdf/issues/38)) ([7db4190](https://github.com/thundr-be/sdk.rdf/commit/7db41905a427b49be478182c9b413300685d66d1))
* use vc in framing test ([#22](https://github.com/thundr-be/sdk.rdf/issues/22)) ([6944a51](https://github.com/thundr-be/sdk.rdf/commit/6944a51d06ab059d27f8aac86526d9c22e3b82db))

## [1.2.0](https://github.com/thundr-be/sdk.rdf/compare/v1.1.0...v1.2.0) (2026-03-17)


### Features

* introduce writer support on rdf proxies ([20d4c09](https://github.com/thundr-be/sdk.rdf/commit/20d4c0907a814d7cb63715727c2000382f73c30a))


### Bug Fixes

* remove deprecated titanium api calls ([9dc0177](https://github.com/thundr-be/sdk.rdf/commit/9dc017725976b8d6618854449619e75869bc8c7f))

## [1.1.0](https://github.com/thundr-be/sdk.rdf/compare/v1.0.0...v1.1.0) (2026-03-12)


### Features

* rewrite documentation ([27461bc](https://github.com/thundr-be/sdk.rdf/commit/27461bc3221e3d1f6b78ff8dc156a213764b09af))
