package org.hypersona.sdk.rdf.reader;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.eclipse.rdf4j.model.util.Models;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Used to distill a submodel out of a model.  This also includes any
 * recursively referenced submodels.  The hard part is to avoid getting into
 * any infinite loops when submodels refer back to a parent model.
 * 
 * Algorithm:
 * - We assume that a model has a specific id (a subject) and a graph (possibly 
 *   the default graph).
 * - Find the first statement that matches the submodel requirements (probably a predicate) 
 *   within the subject/graph of the parent.
 * - When found, remove all statements of the parent model, i.e. those that have the
 *   subject and graph of that model.  Proceed with the remaining statements.
 * - Create a new empty model, this will be the model to return from the algorithm.
 * - If the matching statement points to another graph, add all statements from that graph.
 * - If the match points to the same graph, add all statements with that subject 
 *   (in the same graph).
 * - For each value that is again a resource (i.e. an IRI or a blank node), recursively 
 *   apply this algorithm to the remaining statements with the subject/graph of the 
 *   matching statement.
 *   
 * Should the subject of the initial model not be known, we have to assume that it's 
 * the subject of the first statement encountered.
 * 
 * If multiple statements match the predicate, an exception is thrown.
 */
@Accessors(fluent = true)
@Slf4j
public class SubModelBuilder {

	private final Model model;
	private final Resource parentSubject;

	@Getter @Setter
	private IRI predicate;
	@Getter @Setter
	private Value object;
	@Getter @Setter
	private Resource subject;
	@Getter @Setter
	private Statement statement;
	
	public SubModelBuilder(Model model, Resource parentSubject) {
		this.model = model;
		this.parentSubject = parentSubject;
	}
	
	public RdfReader build() {
		if (statement != null) {
			return buildForStatement();
		}
		if (predicate != null) {
			return buildForPredicate();
		}
		if (subject != null) {
			return buildForSubject();
		}
		throw new IllegalStateException("At least statement, predicate or subject must be specified in order to build a submodel");
	}
	
	/**
	 * Mostly used for internal use, it builds a submodel when the statement
	 * to start from is known.
	 */
	private RdfReader buildForStatement() {
		return buildForStatement(statement, new ModelBuilder().build());
	}
	
	private RdfReader buildForStatement(Statement stat, Model result) {
	    if(stat.getObject() instanceof Resource res) {
    		// Continue with all parent statements removed (to avoid unwanted loops)
    		var filteredModel = removeParentStatements();
    		if (isGraphRef(res)) {
    			// The match points to a named graph
    			addForGraph(filteredModel, stat, result);
    			// TODO determine parent id of graph, this implementation might result
    			// in the wrong id when graph contains multiple nodes
                return new RdfReader(result, Models.subject(result)
                                                   .orElse(null));
    		}
    		else {
    			addForSubject(filteredModel, stat, result);
                return new RdfReader(result, res);
    		}
	    }
	    throw new IllegalArgumentException("Statement %s object is not a resource".formatted(stat));
	}
	
	private boolean isGraphRef(Value val) {
		return model.contexts().contains(val);
	}
	
	private RdfReader buildForPredicate() {
		var result = new ModelBuilder().build();
		var match = findMatch();
		log.debug("Matching statement with parent subject {} for predicate - object {} - {}: {}", parentSubject, predicate, object, match);
		return match.map(value -> buildForStatement(value, result))
				.orElseGet(() -> new RdfReader(result, null));
	}

	/**
	 * @return the statement that matches the predicate/object
	 */
	private Optional<Statement> findMatch() {
		log.trace("Looking up match for subject {}, predicate {} and object {}", parentSubject, predicate, object);
		var matches = model.filter(parentSubject, predicate, object);
		if(matches.size() > 1) {
		    throw new IllegalArgumentException("Expected single match for subject %s, predicate %s and object %s but found multiple: %s".formatted(parentSubject, predicate, object, matches));
		}
        return matches.stream()
                      .findFirst();
	}
	
	private RdfReader buildForSubject() {
		var result = new ModelBuilder().build();
		var filteredModel = removeParentStatements();
		addForSubject(filteredModel, subject, result);
		return new RdfReader(result, subject);
	}
	
	/**
	 * Creates a new model that has all statements from the parent subject and graph removed.
	 */
	private Model removeParentStatements() {
		var newModel = new ModelBuilder().build();
		model.stream()
			 .filter(Predicate.not(this::isParentStatement))
			 .forEach(newModel::add);
		return newModel;
	}
	
	private boolean isParentStatement(Statement stat) {
		// True if both subject and graph are the same
		return stat.getSubject().equals(parentSubject);
	}
	
	/**
	 * Adds all statements in the filtered model to the result model that match the 
	 * graph and object as subject of the given statement.
	 */
	private void addForSubject(Model filteredModel, Statement statement, Model result) {
		// Add all statements that have as subject the object of the given statement.
		if (statement.getObject() instanceof Resource res) {
			addForSubject(filteredModel, res, result);
		}
	}

	private void addForSubject(Model filteredModel, Resource sub, Model result) {
		log.debug("Adding all statements with subject {} to result", sub);
		addStatementsRecursively(filteredModel, filteredModel.filter(sub, null, null), result);
	}
	
	/**
	 * Adds all statements for the same graph to the result
	 */
	private void addForGraph(Model filteredModel, Statement stat, Model result) {
		if (stat.getObject() instanceof Resource res) {
			log.debug("Adding all statements with context {} to result", res);
			addStatementsRecursively(filteredModel, filteredModel.filter(null, null, null, res), result);
		}
	}
	
	private void addStatementsRecursively(Model original, Model src, Model dest) {
		// First add all statements to the result
		log.trace("Adding {} statements from {}", src.size(), src);
		dest.addAll(src);
		// Now recursively add all subnodes pointed to by each statement
		src.stream()
		   .filter(this::isObjectAResource)
		   .map(s -> getSubmodelStatements(original, s))
		   .map(RdfReader::getModel)
		   .forEach(dest::addAll);
	}
	
	private boolean isObjectAResource(Statement s) {
	    return Optional.ofNullable(s.getObject())
	                   .map(Value::isResource)
	                   .orElse(false);
	}
	
	private RdfReader getSubmodelStatements(Model original, Statement s) {
	    return new SubModelBuilder(original, s.getSubject())
                .statement(s)
                .build();
	}
}