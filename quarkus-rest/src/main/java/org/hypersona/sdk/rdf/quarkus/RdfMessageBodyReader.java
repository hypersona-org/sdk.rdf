package org.hypersona.sdk.rdf.quarkus;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.ext.MessageBodyReader;
import jakarta.ws.rs.ext.Provider;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.hypersona.sdk.rdf.annotation.Rdf;

import java.io.InputStream;
import java.lang.annotation.Annotation;
import java.lang.reflect.Type;

@ApplicationScoped
@Provider
@Consumes({RdfMediaTypes.TEXT_TURTLE, RdfMediaTypes.APPLICATION_N_QUADS,
		RdfMediaTypes.APPLICATION_RDF_XML, RdfMediaTypes.APPLICATION_LD_JSON, "*/*"})
public class RdfMessageBodyReader implements MessageBodyReader<Object> {

	private final RdfBodyHandler bodyHandler;
	private final RdfQuarkusConfig config;

	@Inject
	public RdfMessageBodyReader(RdfBodyHandler bodyHandler, RdfQuarkusConfig config) {
		this.bodyHandler = bodyHandler;
		this.config = config;
	}

	@Override
	public boolean isReadable(Class<?> type, Type genericType, Annotation[] annotations, MediaType mediaType) {
		return type.isInterface() && type.isAnnotationPresent(Rdf.class) && isHandledMediaType(mediaType);
	}

	@Override
	public Object readFrom(Class<Object> type, Type genericType, Annotation[] annotations,
						   MediaType mediaType, MultivaluedMap<String, String> httpHeaders,
						   InputStream entityStream) throws WebApplicationException {
		var model = bodyHandler.parseModel(entityStream, mediaType, isJsonLdMediaType(mediaType));
		var subject = RdfProxy.resolveRootSubject(model, type);
		var rdfProxy = new RdfProxy(model, subject);
		return rdfProxy.as(type);
	}

	private boolean isHandledMediaType(MediaType mediaType) {
		if (mediaType.isWildcardType() || mediaType.isWildcardSubtype()) {
			return true;
		}
		return isJsonLdMediaType(mediaType) || RdfMediaTypes.KNOWN_TYPES.contains(RdfMediaTypes.toMediaTypeString(mediaType));
	}

	private boolean isJsonLdMediaType(MediaType mediaType) {
		var type = RdfMediaTypes.toMediaTypeString(mediaType);
		if (RdfMediaTypes.APPLICATION_LD_JSON.equals(type)) {
			return true;
		}
		return config.jsonLdAliases()
				.map(aliases -> aliases.contains(type))
				.orElse(false);
	}
}
