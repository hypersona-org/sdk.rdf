package org.hypersona.sdk.rdf.proxy;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * A mutable variant of {@link RdfProxy} that operates on a cloned model.
 * The original model passed to the constructor is never modified.
 */
public class MutableRdfProxy extends RdfProxy {
    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

    /** May be {@code null} — when null, all writes target the default graph. */
    private final IRI graphContext;

    public MutableRdfProxy(Model model, Resource id) {
        this(model, id, null);
    }

    public MutableRdfProxy(Model model, Resource id, IRI graphContext) {
        super(cloneModel(model), id);
        this.graphContext = graphContext;
    }

    /**
     * Returns the named graph context used for all write operations, if set.
     */
    public Optional<IRI> getGraphContext() {
        return Optional.ofNullable(graphContext);
    }

    /**
     * Sets a literal value for the given subject and predicate.
     * Removes any existing statements for that subject+predicate first.
     * Setting a null value removes the statement entirely.
     */
    void setLiteral(Resource subject, IRI predicate, Object value) {
        setLiteral(subject, predicate, value, "");
    }

    void setLiteral(Resource subject, IRI predicate, Object value, String datatypeOverride) {
        removeInContext(subject, predicate);
        if (value != null) {
            Value rdfValue = toRdfValue(value, datatypeOverride);
            if (graphContext != null) {
                getModel().add(subject, predicate, rdfValue, graphContext);
            } else {
                getModel().add(subject, predicate, rdfValue);
            }
        }
    }

    /**
     * Sets a resource (IRI) link for the given subject and predicate.
     * Removes any existing statements for that subject+predicate first.
     * Setting a null value removes the statement entirely.
     */
    void setResource(Resource subject, IRI predicate, Resource object) {
        removeInContext(subject, predicate);
        if (object != null) {
            if (graphContext != null) {
                getModel().add(subject, predicate, object, graphContext);
            } else {
                getModel().add(subject, predicate, object);
            }
        }
    }

    /**
     * Sets multiple literal values for the given subject and predicate (full replacement).
     * Removes any existing statements for that subject+predicate first.
     * Setting null or empty list removes all statements for that predicate.
     */
    void setLiterals(Resource subject, IRI predicate, List<?> values) {
        setLiterals(subject, predicate, values, "");
    }

    void setLiterals(Resource subject, IRI predicate, List<?> values, String datatypeOverride) {
        removeInContext(subject, predicate);
        if (values != null) {
            for (Object value : values) {
                if (value != null) {
                    Value rdfValue = toRdfValue(value, datatypeOverride);
                    if (graphContext != null) {
                        getModel().add(subject, predicate, rdfValue, graphContext);
                    } else {
                        getModel().add(subject, predicate, rdfValue);
                    }
                }
            }
        }
    }

    /**
     * Merges all statements from another model into this proxy's model.
     */
    void mergeModel(Model other) {
        if (graphContext != null) {
            other.forEach(stmt ->
                    getModel().add(stmt.getSubject(), stmt.getPredicate(), stmt.getObject(), graphContext));
        } else {
            getModel().addAll(other);
        }
    }

    /**
     * Removes statements for the given subject+predicate, scoped to the current graph context.
     * When a named graph is set, only statements in that graph are removed; otherwise all contexts are cleared.
     */
    private void removeInContext(Resource subject, IRI predicate) {
        if (graphContext != null) {
            getModel().remove(subject, predicate, null, graphContext);
        } else {
            getModel().remove(subject, predicate, null);
        }
    }

    private Value toRdfValue(Object value, String datatypeOverride) {
        if (!datatypeOverride.isEmpty()) {
            return VF.createLiteral(value.toString(), VF.createIRI(datatypeOverride));
        }
        return switch (value) {
            case String s -> VF.createLiteral(s);
            case Boolean b -> VF.createLiteral(b);
            case Integer i -> VF.createLiteral(i);
            case OffsetDateTime odt -> VF.createLiteral(odt);
            case Value v -> v;
            default -> VF.createLiteral(value.toString());
        };
    }

    private static Model cloneModel(Model model) {
        var cloned = new LinkedHashModel();
        cloned.addAll(model);
        return cloned;
    }
}
