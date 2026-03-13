package org.hypersona.sdk.rdf.utils;

import com.apicatalog.rdf.model.RdfDataset;
import com.apicatalog.rdf.model.RdfGraph;
import com.apicatalog.rdf.model.RdfResource;
import com.apicatalog.rdf.model.RdfTerm;
import com.apicatalog.rdf.primitive.LangString;
import com.apicatalog.rdf.primitive.Quad;
import com.apicatalog.rdf.primitive.Resource;
import com.apicatalog.rdf.primitive.Triple;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Utility class for working with RDF triples
 */
public class RdfUtils {

	private RdfUtils() {}
    
    /**
     * Converts from TitaniumLD RDF to Rdf4j model.  This is the
     * preferred datatype for this project, because it has a rich
     * featureset as opposed to Titanium RDF.
     */
    public static Model toModel(RdfDataset ds) {
    	var builder = new ModelBuilder();
    	// Add triples from the default graph, and each named graph
    	addTriplesFromGraph(builder.defaultGraph(), ds.defaultGraph());
    	ds.graphNames().forEach(g -> ds.namedGraph(g).ifPresent(m -> addTriplesFromGraph(builder.namedGraph(toResource(g)), m)));
    	return builder.build().unmodifiable();
    }
    
    /**
     * Converts an Rdf4j model into a Titanium-ld dataset
     */
    public static RdfDataset fromModel(Model model) {
    	var ds = new OrderedQuadDataset();
    	model.forEach(stmt -> 
    	    ds.add(Quad.of(toRdfResource(stmt.getSubject()),
							Resource.createIRI(stmt.getPredicate().stringValue()),
							getObject(stmt),
					Optional.ofNullable(stmt.getContext()).map(RdfUtils::toRdfResource)
							.orElse(null))));
    	return ds;
    }
    
    private static RdfTerm getObject(Statement statement) {
    	var obj = statement.getObject();
    	if(obj.isResource()) {
            return toRdfResource((org.eclipse.rdf4j.model.Resource) obj);
        } else if(obj.isLiteral()) {
        	var lit = (Literal)obj;
        	return lit.getLanguage()
        			.map(l -> (com.apicatalog.rdf.primitive.Literal)LangString.of(lit.stringValue(),"http://www.w3.org/1999/02/22-rdf-syntax-ns#langString", l))
        			.orElseGet(() -> com.apicatalog.rdf.primitive.Literal.of(lit.stringValue(), lit.getDatatype().toString()));
        } else {
			throw new IllegalArgumentException("Object must be either a Resource or a Literal: " + obj);
		}
    }
    
    private static RdfResource toRdfResource(org.eclipse.rdf4j.model.Resource res) {
    	if(res.isBNode()) {
    		return Resource.createBlankNode(res.stringValue());
    	} else if(res.isIRI()) {
    		return Resource.createIRI(res.stringValue());
    	} else {
			throw new IllegalArgumentException("Resource must be either a BNode or an IRI: " + res);
		}
    }
    
    private static void addTriplesFromGraph(ModelBuilder builder, RdfGraph graph) {
    	graph.stream().forEach(t -> builder.add(toResource(t.subject()), (IRI)toValue(t.predicate()), toValue(t.object())));
    }

    private static final String BNODE_PREFIX = "_:";
    
    private static Value toValue(RdfTerm res) {
    	var vf = SimpleValueFactory.getInstance();
		if(res.isResource()) {
			var resource = res.asResource();
			if (resource.isBlank()) {
				// Strip the prefix, because otherwise it gets double-wrapped
				var val = resource.value();
				if (val.startsWith(BNODE_PREFIX)) {
					val = val.substring(BNODE_PREFIX.length());
				}
				return vf.createBNode(val);
			}
			if (resource.isIRI()) {
				return vf.createIRI(resource.value());
			}
		}
    	if (res.isLiteral()) {
    	    var literal = res.asLiteral();
    	    // If it's a lang string, invoke different constructor
    	    return literal.language()
    	    		.map(l -> vf.createLiteral(literal.lexicalValue(), l))
    	    		.orElseGet(() -> vf.createLiteral(literal.lexicalValue(), vf.createIRI(literal.datatype())));
    	}
    	throw new IllegalArgumentException("Value must be either a Resource or a Literal: " + res);
    }

    private static org.eclipse.rdf4j.model.Resource toResource(RdfResource res) {
    	var val = toValue(res);
    	if (val instanceof org.eclipse.rdf4j.model.Resource r) {
    		return r;
    	}
    	throw new IllegalArgumentException("Resource must be either a BNode or an IRI: " + res);
    }

	/**
	 * Clones a model.
	 *
	 * @return an exact copy that's equal but not identical to the given input Model
	 */
	public static Model clone(Model input) {
    	var builder = new ModelBuilder();
    	var clone = builder.build();
		clone.addAll(input);
    	return clone;
    }
    
    /**
     * Adds a statement to the given model.  This changes the input model.  This assumes
     * the value is a literal.
     * 
     * @return the input model
     */
    public static Model addStatement(Model m, String subject, String pred, String object) {
        var vf = SimpleValueFactory.getInstance();
        m.add(vf.createIRI(subject), vf.createIRI(pred), vf.createLiteral(object));
        return m; 
    }

	/**
	 * Adds a DateTime statement to the given model.  This changes the input model.  This assumes
	 * the value is a literal.
	 *
	 * @return the input model
	 */
	public static Model addStatement(Model m, String subject, String pred, OffsetDateTime object) {
		var vf = SimpleValueFactory.getInstance();
		m.add(vf.createIRI(subject), vf.createIRI(pred), vf.createLiteral(object));
		return m;
	}

	/**
	 * Adds a DateTime statement to the given model.  This changes the input model.  This assumes
	 * the value is a literal.
	 *
	 * @return the input model
	 * @deprecated use addStatement instead
	 */
	@Deprecated
    public static Model addDateTime(Model m, String subject, String pred, OffsetDateTime object) {
		return addStatement(m, subject, pred, object);
    }

    /**
     * Adds a statement to the given model.  This changes the input model.
     * 
     * @return the input model
     */
	public static Model addStatement(Model m, String subject, String pred, URI object) {
		var vf = SimpleValueFactory.getInstance();
		m.add(vf.createIRI(subject), vf.createIRI(pred), vf.createIRI(object.toString()));
		return m; 
	}
}
