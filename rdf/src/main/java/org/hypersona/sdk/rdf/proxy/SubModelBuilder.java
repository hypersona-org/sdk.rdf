package org.hypersona.sdk.rdf.proxy;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.util.ModelBuilder;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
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
 *
 * A model without named graphs needs no recursion: the submodel is every statement of the
 * resources that can be reached from the start without passing the parent, so each resource
 * is visited once.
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
	@Getter @Setter
	private boolean graphRef;

	public SubModelBuilder(Model model, Resource parentSubject) {
		this.model = model;
		this.parentSubject = parentSubject;
	}

	public RdfProxy build() {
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
	private RdfProxy buildForStatement() {
		return buildForStatement(statement, new ModelBuilder().build());
	}

	private RdfProxy buildForStatement(Statement stat, Model result) {
	    if(stat.getObject() instanceof Resource res) {
    		if (!graphRef && hasOnlyTheDefaultGraph()) {
    			addReachable(res, result);
    			return new RdfProxy(result, res);
    		}
    		// Continue with all parent statements removed (to avoid unwanted loops)
    		var filteredModel = removeParentStatements();
    		if (graphRef || isGraphRef(res)) {
    			// The match points to a named graph
    			addForGraph(filteredModel, stat, result);
                return new RdfProxy(result, resolveGraphRootSubject(result));
    		}
    		else {
    			addForSubject(filteredModel, stat, result);
                return new RdfProxy(result, res);
    		}
	    }
	    throw new IllegalArgumentException("Statement %s object is not a resource".formatted(stat));
	}

	private boolean isGraphRef(Value val) {
		return model.contexts().contains(val);
	}

	/**
	 * Resolves the root subject of a named graph result model.
	 * A root subject is one that appears as a subject but not as the object of
	 * any other statement in the model, preferring IRIs over blank nodes.
	 */
	private Resource resolveGraphRootSubject(Model result) {
		var subjects = result.subjects();
		var objects = result.objects();
		// Root subjects: subjects that are not referenced as objects by other statements
		var roots = subjects.stream()
				.filter(s -> !objects.contains(s))
				.toList();
		if (!roots.isEmpty()) {
			return roots.stream()
					.filter(Resource::isIRI)
					.findFirst()
					.orElse(roots.getFirst());
		}
		// Fallback: prefer IRIs over blank nodes
		return subjects.stream()
				.filter(Resource::isIRI)
				.findFirst()
				.or(() -> subjects.stream().findFirst())
				.orElse(null);
	}

	private RdfProxy buildForPredicate() {
		var result = new ModelBuilder().build();
		var match = findMatch();
		log.debug("Matching statement with parent subject {} for predicate - object {} - {}: {}", parentSubject, predicate, object, match);
		return match.map(value -> buildForStatement(value, result))
				.orElseGet(() -> new RdfProxy(result, null));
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

	private RdfProxy buildForSubject() {
		var result = new ModelBuilder().build();
		if (hasOnlyTheDefaultGraph()) {
			addReachable(subject, result);
			return new RdfProxy(result, subject);
		}
		var filteredModel = removeParentStatements();
		addForSubject(filteredModel, subject, result);
		return new RdfProxy(result, subject);
	}

	private boolean hasOnlyTheDefaultGraph() {
		return model.contexts().stream().allMatch(Objects::isNull);
	}

	/**
	 * Adds the statements of {@code start} and of every resource it reaches, depth first, leaving out
	 * those of the parent subject.
	 */
	private void addReachable(Resource start, Model result) {
		var visited = new HashSet<Resource>();
		visited.add(parentSubject);
		var pending = new ArrayDeque<Iterator<Statement>>();
		addSubject(start, visited, pending, result);
		while (!pending.isEmpty()) {
			var statements = pending.peek();
			if (!statements.hasNext()) {
				pending.pop();
			} else if (statements.next().getObject() instanceof Resource reached) {
				addSubject(reached, visited, pending, result);
			}
		}
	}

	private void addSubject(Resource resource, Set<Resource> visited, Deque<Iterator<Statement>> pending,
							Model result) {
		if (visited.add(resource)) {
			var statements = model.filter(resource, null, null);
			result.addAll(statements);
			pending.push(statements.iterator());
		}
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
		   .map(RdfProxy::getModel)
		   .forEach(dest::addAll);
	}

	private boolean isObjectAResource(Statement s) {
	    return Optional.ofNullable(s.getObject())
	                   .map(Value::isResource)
	                   .orElse(false);
	}

	private RdfProxy getSubmodelStatements(Model original, Statement s) {
	    return new SubModelBuilder(original, s.getSubject())
                .statement(s)
                .build();
	}
}
