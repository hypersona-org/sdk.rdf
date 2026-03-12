package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * A mutable variant of {@link RdfReader} that operates on a cloned model.
 * The original model passed to the constructor is never modified.
 */
public class MutableRdfReader extends RdfReader {
    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

    public MutableRdfReader(Model model, Resource id) {
        super(cloneModel(model), id);
    }

    /**
     * Sets a literal value for the given subject and predicate.
     * Removes any existing statements for that subject+predicate first.
     * Setting a null value removes the statement entirely.
     */
    void setLiteral(Resource subject, IRI predicate, Object value) {
        getModel().remove(subject, predicate, null);
        if (value != null) {
            Value rdfValue = toRdfValue(value);
            getModel().add(subject, predicate, rdfValue);
        }
    }

    /**
     * Sets a resource (IRI) link for the given subject and predicate.
     * Removes any existing statements for that subject+predicate first.
     * Setting a null value removes the statement entirely.
     */
    void setResource(Resource subject, IRI predicate, Resource object) {
        getModel().remove(subject, predicate, null);
        if (object != null) {
            getModel().add(subject, predicate, object);
        }
    }

    /**
     * Sets multiple literal values for the given subject and predicate (full replacement).
     * Removes any existing statements for that subject+predicate first.
     * Setting null or empty list removes all statements for that predicate.
     */
    void setLiterals(Resource subject, IRI predicate, List<?> values) {
        getModel().remove(subject, predicate, null);
        if (values != null) {
            for (Object value : values) {
                if (value != null) {
                    Value rdfValue = toRdfValue(value);
                    getModel().add(subject, predicate, rdfValue);
                }
            }
        }
    }

    /**
     * Sets multiple resource links for the given subject and predicate (full replacement).
     */
    void setResources(Resource subject, IRI predicate, List<Resource> resources) {
        getModel().remove(subject, predicate, null);
        if (resources != null) {
            for (Resource resource : resources) {
                if (resource != null) {
                    getModel().add(subject, predicate, resource);
                }
            }
        }
    }

    /**
     * Merges all statements from another model into this reader's model.
     */
    void mergeModel(Model other) {
        getModel().addAll(other);
    }

    private Value toRdfValue(Object value) {
        if (value instanceof String s) {
            return VF.createLiteral(s);
        } else if (value instanceof Integer i) {
            return VF.createLiteral(i);
        } else if (value instanceof OffsetDateTime odt) {
            return VF.createLiteral(odt);
        } else if (value instanceof Value v) {
            return v;
        } else {
            return VF.createLiteral(value.toString());
        }
    }

    private static Model cloneModel(Model model) {
        var cloned = new LinkedHashModel();
        cloned.addAll(model);
        return cloned;
    }
}
