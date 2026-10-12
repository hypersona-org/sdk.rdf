package org.hypersona.sdk.rdf.quarkus;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.json.JsonStructure;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.ext.MessageBodyWriter;
import jakarta.ws.rs.ext.Provider;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.hypersona.sdk.rdf.proxy.RdfProxyAware;
import org.hypersona.sdk.rdf.annotation.JsonLdContext;
import org.hypersona.sdk.rdf.annotation.Rdf;

import java.io.OutputStream;
import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

@ApplicationScoped
@Provider
@Produces({RdfMediaTypes.TEXT_TURTLE, RdfMediaTypes.APPLICATION_N_QUADS,
		RdfMediaTypes.APPLICATION_RDF_XML, RdfMediaTypes.APPLICATION_LD_JSON, "*/*"})
public class RdfMessageBodyWriter implements MessageBodyWriter<Object> {

	private final RdfBodyHandler bodyHandler;
	private final Instance<JsonLdContextResolver> contextResolver;
	private final Instance<JsonLdFrameResolver> frameResolver;
	private final RdfQuarkusConfig config;

	@Inject
	public RdfMessageBodyWriter(RdfBodyHandler bodyHandler, Instance<JsonLdContextResolver> contextResolver,
								Instance<JsonLdFrameResolver> frameResolver, RdfQuarkusConfig config) {
		this.bodyHandler = bodyHandler;
		this.contextResolver = contextResolver;
		this.frameResolver = frameResolver;
		this.config = config;
	}

	/**
	 * Creates a writer without a {@link JsonLdFrameResolver}: JSON-LD always uses the generated frame.
	 */
	public RdfMessageBodyWriter(RdfBodyHandler bodyHandler, Instance<JsonLdContextResolver> contextResolver,
								RdfQuarkusConfig config) {
		this(bodyHandler, contextResolver, null, config);
	}

	@Override
	public boolean isWriteable(Class<?> type, Type genericType, Annotation[] annotations, MediaType mediaType) {
		return findRdfInterface(type).isPresent() && isHandledMediaType(mediaType);
	}

	@Override
	public void writeTo(Object entity, Class<?> type, Type genericType, Annotation[] annotations,
						MediaType mediaType, MultivaluedMap<String, Object> httpHeaders,
						OutputStream entityStream) throws WebApplicationException {
		var rdfInterface = findRdfInterface(entity.getClass())
				.orElseThrow(() -> new IllegalStateException("No @Rdf interface found on " + entity.getClass()));

		var rdfProxy = extractProxy(entity);
		var contextUris = resolveContextUris(rdfInterface);
		var isJsonLd = isJsonLdMediaType(mediaType);

		if (isJsonLd) {
			var frame = resolveFrame(rdfInterface, rdfProxy, contextUris);
			if (frame.isPresent()) {
				bodyHandler.writeFramedJsonLd(rdfProxy.getModel(), frame.get(), entityStream, config.jsonLdNativeTypes());
				return;
			}
		}
		bodyHandler.writeModel(rdfProxy.getModel(), rdfProxy.getIdResource(), entityStream, mediaType, contextUris,
				isJsonLd, config.jsonLdNativeTypes());
	}

	private Optional<JsonStructure> resolveFrame(Class<?> rdfInterface, RdfProxy rdfProxy, String[] contextUris) {
		if (frameResolver == null || frameResolver.isUnsatisfied()) {
			return Optional.empty();
		}
		return Objects.requireNonNull(
				frameResolver.get().resolveFrame(rdfInterface, rdfProxy, bodyHandler.buildContext(contextUris)),
				"JsonLdFrameResolver must return an Optional, never null");
	}

	private boolean isHandledMediaType(MediaType mediaType) {
		if (mediaType == null || mediaType.isWildcardType() || mediaType.isWildcardSubtype()) {
			return true;
		}
		return isJsonLdMediaType(mediaType) || RdfMediaTypes.KNOWN_TYPES.contains(RdfMediaTypes.toMediaTypeString(mediaType));
	}

	private boolean isJsonLdMediaType(MediaType mediaType) {
		if (mediaType == null) {
			return false;
		}
		var type = RdfMediaTypes.toMediaTypeString(mediaType);
		if (RdfMediaTypes.APPLICATION_LD_JSON.equals(type)) {
			return true;
		}
		return config.jsonLdAliases()
				.map(aliases -> aliases.contains(type))
				.orElse(false);
	}

	private RdfProxy extractProxy(Object entity) {
		if (entity instanceof RdfProxyAware aware) {
			return aware.getProxy();
		}
		return RdfProxy.fromProxy(entity)
				.orElseThrow(() -> new IllegalStateException(
						"Cannot extract RdfProxy from entity. Ensure the @Rdf interface extends RdfProxyAware or is a proxy created by RdfProxy.as()"));
	}

	private String[] resolveContextUris(Class<?> rdfInterface) {
		if (!contextResolver.isUnsatisfied()) {
			var resolved = contextResolver.get().resolveContext(rdfInterface);
			if (resolved != null) {
				return resolved;
			}
		}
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
