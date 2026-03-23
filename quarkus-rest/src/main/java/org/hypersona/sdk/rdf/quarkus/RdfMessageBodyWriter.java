package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.ext.MessageBodyWriter;
import jakarta.ws.rs.ext.Provider;
import org.hypersona.sdk.rdf.reader.RdfProxy;
import org.hypersona.sdk.rdf.reader.RdfProxyAware;
import org.hypersona.sdk.rdf.reader.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;

import java.io.OutputStream;
import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Optional;

/**
 * JAX-RS MessageBodyWriter that serializes @Rdf proxy instances into
 * RDF content (Turtle, NQuads, RDF/XML, JSON-LD).
 */
@Provider
@Produces({RdfMediaTypes.TEXT_TURTLE, RdfMediaTypes.APPLICATION_N_QUADS,
		RdfMediaTypes.APPLICATION_RDF_XML, RdfMediaTypes.APPLICATION_LD_JSON})
public class RdfMessageBodyWriter implements MessageBodyWriter<Object> {

	private final RdfBodyHandler bodyHandler;
	private final JsonLdContextResolver contextResolver;

	public RdfMessageBodyWriter(RdfBodyHandler bodyHandler, JsonLdContextResolver contextResolver) {
		this.bodyHandler = bodyHandler;
		this.contextResolver = contextResolver;
	}

	@Override
	public boolean isWriteable(Class<?> type, Type genericType, Annotation[] annotations, MediaType mediaType) {
		return findRdfInterface(type).isPresent();
	}

	@Override
	public void writeTo(Object entity, Class<?> type, Type genericType, Annotation[] annotations,
						MediaType mediaType, MultivaluedMap<String, Object> httpHeaders,
						OutputStream entityStream) throws WebApplicationException {
		var rdfInterface = findRdfInterface(entity.getClass())
				.orElseThrow(() -> new IllegalStateException("No @Rdf interface found on " + entity.getClass()));

		var rdfProxy = extractProxy(entity);
		var contextUris = resolveContextUris(rdfInterface);

		bodyHandler.writeModel(rdfProxy.getModel(), rdfProxy.getIdResource(), entityStream, mediaType, contextUris);
	}

	private RdfProxy extractProxy(Object entity) {
		// Try RdfProxyAware first (public contract)
		if (entity instanceof RdfProxyAware aware) {
			return aware.getProxy();
		}
		// Fall back to extracting from proxy invocation handler
		return RdfProxy.fromProxy(entity)
				.orElseThrow(() -> new IllegalStateException(
						"Cannot extract RdfProxy from entity. Ensure the @Rdf interface extends RdfProxyAware or is a proxy created by RdfProxy.as()"));
	}

	private String[] resolveContextUris(Class<?> rdfInterface) {
		// CDI resolver takes priority
		if (contextResolver != null) {
			var resolved = contextResolver.resolveContext(rdfInterface);
			if (resolved != null) {
				return resolved;
			}
		}
		// Fall back to @JsonLdContext annotation
		return Optional.ofNullable(rdfInterface.getAnnotation(JsonLdContext.class))
				.map(JsonLdContext::value)
				.orElse(null);
	}

	private Optional<Class<?>> findRdfInterface(Class<?> type) {
		return Arrays.stream(type.getInterfaces())
				.filter(iface -> iface.isAnnotationPresent(Rdf.class))
				.findFirst();
	}
}
