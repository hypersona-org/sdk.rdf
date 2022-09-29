package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.document.JsonDocument;
import jakarta.json.JsonArray;
import jakarta.json.JsonValue;

/**
 * A wrapper for an expanded Json-LD document that can be passed to an ExpandedDocumentFramer.
 *
 * @param document the original Json-LD document, which is not necessarily expanded
 * @param expandedDocument a Json structure containing the expanded representation (which is always an array) of the according document
 *
 * @see ExpandedDocumentFramer
 */
public record ExpandedDocument(Document document, JsonArray expandedDocument) {

	/**
	 * Creates an ExpandedDocument containing an empty expanded Json-LD document.
	 * This may be useful if you need a "null-frame".
	 */
	public static ExpandedDocument empty() {
		return new ExpandedDocument(JsonDocument.of(JsonValue.EMPTY_JSON_OBJECT), JsonValue.EMPTY_JSON_ARRAY);
	}
}
