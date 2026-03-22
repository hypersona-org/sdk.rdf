package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Resource;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

class InvocationHandlerUtils {

    static String getString(RdfProxy reader, String predicate) {
        return getQuadValue(reader, predicate, Quad::getString);
    }

    static Integer getInt(RdfProxy reader, String predicate) {
        return getQuadValue(reader, predicate, Quad::getInt);
    }

    static Boolean getBoolean(RdfProxy reader, String predicate) {
        return getQuadValue(reader, predicate, Quad::getBoolean);
    }

    static Quad getQuad(RdfProxy reader, String predicate) {
        return query(reader, predicate)
                .findFirst()
                .orElse(null);
    }

    static List<Quad> getQuads(RdfProxy reader, String predicate) {
        return query(reader, predicate)
                .toList();
    }

    static OffsetDateTime getOffsetDatetime(RdfProxy reader, String predicate) {
        return getQuadValue(reader, predicate, Quad::getDateTime);
    }

    static RdfProxy getRdfProxy(RdfProxy reader, String predicate) {
        return reader.subModelReaderByPredicate(predicate);
    }

    static List<String> getStrings(RdfProxy reader, String predicate) {
        return query(reader, predicate)
                .map(Quad::getString)
                .toList();
    }

    static List<RdfProxy> getRdfProxies(RdfProxy reader, String predicate) {
        return getListIds(reader, predicate).stream()
                                            .map(reader::subModelReaderById)
                                            .toList();
    }

    static Stream<Quad> query(RdfProxy reader, String predicate) {
        return reader.getQuads(Query.subjectAndPredicate(reader.getIdResource(), predicate))
                     .stream();
    }

    static <T> T getQuadValue(RdfProxy reader, String predicate, Function<Quad, T> mapper) {
        var quads = query(reader, predicate)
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

    static IRI getIri(RdfProxy reader, String predicate) {
        return getQuadValue(reader, predicate, q -> asIri(q, predicate));
    }

    static List<IRI> getIris(RdfProxy reader, String predicate) {
        return query(reader, predicate)
                .map(q -> asIri(q, predicate))
                .toList();
    }

    static URI getUri(RdfProxy reader, String predicate) {
        return getQuadValue(reader, predicate, q -> URI.create(asIri(q, predicate).toString()));
    }

    static List<URI> getUris(RdfProxy reader, String predicate) {
        return query(reader, predicate)
                .map(q -> URI.create(asIri(q, predicate).toString()))
                .toList();
    }

    static <E extends Enum<E>> E getEnum(RdfProxy reader, String predicate, Class<E> enumType) {
        return getQuadValue(reader, predicate, q -> EnumRdfValueResolver.fromIri(enumType, asIri(q, predicate).toString()));
    }

    static <E extends Enum<E>> List<E> getEnums(RdfProxy reader, String predicate, Class<E> enumType) {
        return query(reader, predicate)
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

    static List<Resource> getListIds(RdfProxy reader, String predicate) {
        return reader.getQuads(Query.subjectAndPredicate(reader.getIdResource(), predicate))
                     .stream()
                     .map(Quad::getObject)
                     .filter(Resource.class::isInstance)
                     .map(Resource.class::cast)
                     .toList();
    }

    private InvocationHandlerUtils() {}
}
