package org.hypersona.sdk.rdf.proxy;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

class InvocationHandlerUtils {

    static String getString(RdfProxy proxy, String predicate) {
        return getQuadValue(proxy, predicate, Quad::getString);
    }

    static Integer getInt(RdfProxy proxy, String predicate) {
        return getQuadValue(proxy, predicate, Quad::getInt);
    }

    static Boolean getBoolean(RdfProxy proxy, String predicate) {
        return getQuadValue(proxy, predicate, Quad::getBoolean);
    }

    static Quad getQuad(RdfProxy proxy, String predicate) {
        return query(proxy, predicate)
                .findFirst()
                .orElse(null);
    }

    static List<Quad> getQuads(RdfProxy proxy, String predicate) {
        return query(proxy, predicate)
                .toList();
    }

    static OffsetDateTime getOffsetDatetime(RdfProxy proxy, String predicate) {
        return getQuadValue(proxy, predicate, Quad::getDateTime);
    }

    static RdfProxy getRdfProxy(RdfProxy proxy, String predicate) {
        return proxy.subModelReaderByPredicate(predicate);
    }

    static List<String> getStrings(RdfProxy proxy, String predicate) {
        return query(proxy, predicate)
                .map(Quad::getString)
                .toList();
    }

    static List<RdfProxy> getRdfProxies(RdfProxy proxy, String predicate) {
        return getListIds(proxy, predicate).stream()
                                            .map(proxy::subModelReaderById)
                                            .toList();
    }

    static Stream<Quad> query(RdfProxy proxy, String predicate) {
        return proxy.getQuads(Query.subjectAndPredicate(proxy.getIdResource(), predicate))
                     .stream();
    }

    static <T> T getQuadValue(RdfProxy proxy, String predicate, Function<Quad, T> mapper) {
        var quads = query(proxy, predicate)
                .limit(2)
                .toList();

        if(quads.size() == 1) {
            return mapper.apply(quads.getFirst());
        } else if(quads.isEmpty()) {
            return null;
        } else {
            throw new IllegalArgumentException("Predicate has more than one value: %s".formatted(predicate));
        }
    }

    static IRI getIri(RdfProxy proxy, String predicate) {
        return getQuadValue(proxy, predicate, q -> asIri(q, predicate));
    }

    static List<IRI> getIris(RdfProxy proxy, String predicate) {
        return query(proxy, predicate)
                .map(q -> asIri(q, predicate))
                .toList();
    }

    static Value getValue(RdfProxy proxy, String predicate) {
        return getQuadValue(proxy, predicate, Quad::getObject);
    }

    static List<Value> getValues(RdfProxy proxy, String predicate) {
        return query(proxy, predicate)
                .map(Quad::getObject)
                .toList();
    }

    static URI getUri(RdfProxy proxy, String predicate) {
        return getQuadValue(proxy, predicate, q -> URI.create(asIri(q, predicate).toString()));
    }

    static List<URI> getUris(RdfProxy proxy, String predicate) {
        return query(proxy, predicate)
                .map(q -> URI.create(asIri(q, predicate).toString()))
                .toList();
    }

    static <E extends Enum<E>> E getEnum(RdfProxy proxy, String predicate, Class<E> enumType) {
        return getQuadValue(proxy, predicate, q -> EnumRdfValueResolver.fromIri(enumType, asIri(q, predicate).toString()));
    }

    static <E extends Enum<E>> List<E> getEnums(RdfProxy proxy, String predicate, Class<E> enumType) {
        return query(proxy, predicate)
                .map(q -> EnumRdfValueResolver.fromIri(enumType, asIri(q, predicate).toString()))
                .toList();
    }

    private static IRI asIri(Quad q, String predicate) {
        var object = q.getObject();
        if (!(object instanceof IRI iri)) {
            throw new IllegalStateException(
                    "Expected an IRI for predicate <%s> but got: %s (%s)".formatted(
                            predicate,
                            object,
                            object == null ? "null" : object.getClass().getSimpleName()));
        }
        return iri;
    }

    static List<Resource> getListIds(RdfProxy proxy, String predicate) {
        return proxy.getQuads(Query.subjectAndPredicate(proxy.getIdResource(), predicate))
                     .stream()
                     .map(Quad::getObject)
                     .filter(Resource.class::isInstance)
                     .map(Resource.class::cast)
                     .toList();
    }

    private InvocationHandlerUtils() {}
}
