package org.hypersona.sdk.rdf.quarkus;

import jakarta.json.JsonStructure;
import org.hypersona.sdk.rdf.ModelWithId;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;

import java.util.Optional;

/**
 * Optional CDI hook that supplies a custom JSON-LD frame for an {@code @Rdf} type, mirroring
 * {@link JsonLdContextResolver}. Implement it as a CDI bean when the generated frame (root {@code @id} plus the
 * resolved context) is not enough, e.g. to default a property that has no triples:
 * {@code "items": {"@default": []}}.
 *
 * <p>{@link RdfMessageBodyWriter} consults it for JSON-LD media types only. When it returns a frame, the model is
 * framed with {@link RdfToJsonLdConverter#convert(org.eclipse.rdf4j.model.Model, JsonStructure)} (native types still
 * follow {@code quarkus.rdf.json-ld-native-types}); when it returns {@link Optional#empty()}, the generated frame is
 * used as before.</p>
 */
public interface JsonLdFrameResolver {

	/**
	 * Resolves the JSON-LD frame for the given entity.
	 *
	 * @param rdfType the {@code @Rdf}-annotated interface of the entity
	 * @param model   the entity's model and root subject
	 * @param context the resolved JSON-LD context (from {@link JsonLdContextResolver} or {@code @JsonLdContext});
	 *                an empty array when none is set. Put {@code context.asJson()} in the frame's {@code @context}
	 *                to compact with it. Put {@code context.documentContext()} there when the document should carry
	 *                the profile IRI (a string when one is declared, an array when several are).
	 * @return the frame to use, or empty to use the generated frame; never {@code null}
	 */
	Optional<JsonStructure> resolveFrame(Class<?> rdfType, ModelWithId model, RdfToJsonLdConverter.Context context);
}
