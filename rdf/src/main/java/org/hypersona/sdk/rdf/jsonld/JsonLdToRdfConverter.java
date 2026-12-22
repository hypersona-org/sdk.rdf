package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.rdf.model.RdfDataset;
import com.apicatalog.rdf.model.RdfQuad;
import com.apicatalog.rdf.model.RdfResource;
import com.apicatalog.rdf.model.RdfTerm;
import com.apicatalog.rdf.primitive.Quad;
import com.apicatalog.rdf.primitive.flow.QuadAcceptor;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdOptions;
import com.apicatalog.jsonld.deseralization.JsonLdToRdf;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.http.media.MediaType;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.processor.ExpansionProcessor;
import com.apicatalog.rdf.api.RdfQuadConsumer;
import tools.jackson.core.JacksonException;
import tools.jackson.core.TreeNode;
import org.eclipse.rdf4j.model.Model;

import java.io.StringReader;
import java.util.function.Consumer;
import tools.jackson.databind.ObjectMapper;

/**
 * Converts an object (presumably parsed Json-LD) to an Rdf dataset.
 *
 * @throws JsonLdException when something goes wrong processing a Json-LD structure.
 */
public class JsonLdToRdfConverter {

	private final DocumentLoader documentLoader;
	private final ObjectMapper mapper;

	public JsonLdToRdfConverter(DocumentLoader documentLoader) {
		this(documentLoader, new ObjectMapper());
	}

	public JsonLdToRdfConverter(DocumentLoader documentLoader, ObjectMapper mapper) {
		this.documentLoader = documentLoader;
		this.mapper = mapper;
	}
	
	/**
	 * Converts the given Json string to an Rdf4j model
	 */
	public Model toRdf4jModel(String json) {
		// We can't use Rdf4j Rio to parse directly from JsonLD because it only
		// supports v1.0, so we use Titanium instead and then convert to Rdf4j.
		return toRdf4jModel(json, quad -> { });
	}

	/**
	 * Converts the given Json string to an Rdf4j model, and shows each statement to {@code statements} before it is
	 * kept. A caller can hold what one document may make to a limit of its own: what {@code statements} throws ends
	 * the conversion and reaches the caller as it is.
	 *
	 * @param statements called for each statement, in the order they are made, after the document is expanded. Equal
	 *                   values of one property are merged before that; a statement written in two ways can come twice
	 */
	public Model toRdf4jModel(String json, Consumer<RdfQuad> statements) {
		return RdfUtils.toModel(toRdf(asDocument(json), statements));
	}
	
	/**
	 * Converts the given Json structure to an Rdf4j model
	 */
	public Model toRdf4jModel(TreeNode json) {
		// Serialize to string, then back to a document.  This is not very efficient, 
		// but due to the nature of Json parsing and the fact that sometimes the RDF is
		// embedded in "regular" Json, we can't get the string representation at Jackson
		// parsing moment.  The only possible alternative would be to traverse the 
		// tree here and convert it directly into jakarta.json structure.  But this could
		// lead to errors on version changes, so we opt for the safest (albeit probably
		// slowest) way here.
		try {
            return toRdf4jModel(mapper.writeValueAsString(json));
		} catch(JacksonException ex) {
		    throw new JsonLdException("Unable to write the json TreeNode to a string for further processing as Json-LD", ex);
		}
	}

	RdfDataset toRdf(Document doc) {
		return toRdf(doc, quad -> { });
	}

	private RdfDataset toRdf(Document doc, Consumer<RdfQuad> statements) {
		try {
			var rdfDataset = new OrderedQuadDataset();
			var acceptor = new QuadAcceptor(rdfDataset) {
				@Override
				public QuadAcceptor quad(RdfResource subject, RdfResource predicate, RdfTerm object, RdfResource graph) {
					var quad = Quad.of(subject, predicate, object, graph);
					statements.accept(quad);
					return super.quad(quad);
				}
			};
			toRdf(acceptor, doc, new JsonLdOptions(documentLoader));
			return rdfDataset;
		} catch(JsonLdError ex) {
		    throw new JsonLdException("Unable to convert Json-LD to RDF", ex);
		}
	}

	static void toRdf(RdfQuadConsumer consumer, Document document, JsonLdOptions options) throws JsonLdError {
		JsonLdToRdf
				.with(LinearNodeMapBuilder.build(ExpansionProcessor.expand(document, new JsonLdOptions(options), false)))
				.produceGeneralizedRdf(options.isProduceGeneralizedRdf())
				.rdfDirection(options.getRdfDirection())
				.uriValidation(options.getUriValidation())
				.provide(consumer);
	}
	
	private Document asDocument(String json) {
		try (var r = new StringReader(json)) {
			return JsonDocument.of(MediaType.JSON_LD, r);
		}
		catch(JsonLdError ex) {
			throw new JsonLdException("Unable to parse Json-LD", ex);
		}
	}
}
