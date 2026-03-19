package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Resource;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

class InvocationHandlerUtils {

    static String getString(RdfReader reader, String predicate) {
        return getQuadValue(reader, predicate, Quad::getString);
    }
    
    static Integer getInt(RdfReader reader, String predicate) {
        return getQuadValue(reader, predicate, Quad::getInt);
    }
    
    static Quad getQuad(RdfReader reader, String predicate) {
        return query(reader, predicate)
                .findFirst()
                .orElse(null);
    }
    
    static List<Quad> getQuads(RdfReader reader, String predicate) {
        return query(reader, predicate)
                .toList();
    }

    static OffsetDateTime getOffsetDatetime(RdfReader reader, String predicate) {
        return getQuadValue(reader, predicate, Quad::getDateTime);
    }

    static RdfReader getRdfReader(RdfReader reader, String predicate) {
        return reader.subModelReaderByPredicate(predicate);
    }

    static List<String> getStrings(RdfReader reader, String predicate) {
        return query(reader, predicate)
                .map(Quad::getString)
                .toList();
    }
    
    static List<RdfReader> getRdfReaders(RdfReader reader, String predicate) {
        return getListIds(reader, predicate).stream()
                                            .map(reader::subModelReaderById)
                                            .toList();
    }
    
    static Stream<Quad> query(RdfReader reader, String predicate) {
        return reader.getQuads(Query.subjectAndPredicate(reader.getIdResource(), predicate))
                     .stream();
    }
    
    static <T> T getQuadValue(RdfReader reader, String predicate, Function<Quad, T> mapper) {
        var quads = query(reader, predicate)
                .limit(2)
                .toList();

        if(quads.size() == 1) {
            return mapper.apply(quads.get(0));
        } else if(quads.isEmpty()) {
            return null;
        } else {
            throw new IllegalArgumentException("Predicate has more than one value: %s".formatted(predicate));
        }
    }
    
    static IRI getIri(RdfReader reader, String predicate) {
        return getQuadValue(reader, predicate, q -> (IRI) q.getObject());
    }

    static List<IRI> getIris(RdfReader reader, String predicate) {
        return query(reader, predicate)
                .map(q -> (IRI) q.getObject())
                .toList();
    }

    static URI getUri(RdfReader reader, String predicate) {
        return getQuadValue(reader, predicate, q -> URI.create(((IRI) q.getObject()).toString()));
    }

    static List<URI> getUris(RdfReader reader, String predicate) {
        return query(reader, predicate)
                .map(q -> URI.create(((IRI) q.getObject()).toString()))
                .toList();
    }

    static <E extends Enum<E>> E getEnum(RdfReader reader, String predicate, Class<E> enumType) {
        return getQuadValue(reader, predicate, q -> {
            var iriString = ((IRI) q.getObject()).toString();
            return EnumRdfValueResolver.fromIri(enumType, iriString);
        });
    }

    static <E extends Enum<E>> List<E> getEnums(RdfReader reader, String predicate, Class<E> enumType) {
        return query(reader, predicate)
                .map(q -> {
                    var iriString = ((IRI) q.getObject()).toString();
                    return EnumRdfValueResolver.fromIri(enumType, iriString);
                })
                .toList();
    }

    static List<Resource> getListIds(RdfReader reader, String predicate) {
        return reader.getQuads(Query.subjectAndPredicate(reader.getIdResource(), predicate))
                     .stream()
                     .map(Quad::getObject)
                     .filter(Resource.class::isInstance)
                     .map(Resource.class::cast)
                     .toList();
    }

    private InvocationHandlerUtils() {}
}
