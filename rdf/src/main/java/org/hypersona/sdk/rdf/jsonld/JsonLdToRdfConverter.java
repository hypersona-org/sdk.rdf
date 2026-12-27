package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.Document;
import com.apicatalog.jsonld.Options;
import com.apicatalog.jsonld.Options.ProcessingPolicy;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.processor.Expander;
import com.apicatalog.jsonld.runtime.Execution;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.TreeNode;
import tools.jackson.databind.ObjectMapper;

import java.io.StringReader;
import java.util.function.Consumer;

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
		return toRdf4jModel(json, statement -> { });
	}

	/**
	 * Converts the given Json string to an Rdf4j model, and shows each statement to {@code statements} before it is
	 * kept. A caller can hold what one document may make to a limit of its own: what {@code statements} throws ends
	 * the conversion and reaches the caller as it is.
	 *
	 * @param statements called for each statement, in the order they are made, after the document is expanded. Equal
	 *                   values of one property are merged before that; a statement written in two ways can come twice
	 */
	public Model toRdf4jModel(String json, Consumer<Statement> statements) {
		return toModel(JsonLdDocuments.read(new StringReader(json)), statements);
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

	private Model toModel(Document document, Consumer<Statement> statements) {
		var model = new LinkedHashModel();
		try {
			toStatements(document, options(documentLoader), statement -> {
				statements.accept(statement);
				model.add(statement);
			});
		} catch (com.apicatalog.jsonld.JsonLdException ex) {
			throw new JsonLdException("Unable to convert Json-LD to RDF", ex);
		} catch (NullPointerException | ClassCastException ex) {
			// Titanium 2.0.1 has no other answer to some malformed documents, such as a "@type" that holds a number.
			throw new JsonLdException("Unable to convert malformed Json-LD to RDF", ex);
		}
		return model.unmodifiable();
	}

	/**
	 * What Titanium 2 leaves out it reports in the log by default, with the name or the value it left out. A document can
	 * hold personal data, so nothing is reported.
	 */
	static Options options(DocumentLoader loader) {
		return Options.with(loader).processingPolicy(ProcessingPolicy.Ignore);
	}

	static void toStatements(Document document, Options options, Consumer<Statement> statements)
			throws com.apicatalog.jsonld.JsonLdException {
		var expanded = Expander.expand(document, options, Execution.create(options));
		new StatementEmitter(LinearNodeMapBuilder.build(expanded), statements).emit();
	}
}
