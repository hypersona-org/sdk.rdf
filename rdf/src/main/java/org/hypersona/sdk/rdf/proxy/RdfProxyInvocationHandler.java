package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.exceptions.InvalidRdfProxyException;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.validation.ErrorKind;
import org.hypersona.sdk.rdf.validation.ValidationError;
import org.hypersona.sdk.rdf.validation.ValidationResult;
import org.eclipse.rdf4j.model.Resource;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.BiFunction;

class RdfProxyInvocationHandler implements InvocationHandler {
    private final RdfProxy proxy;
    private final DynamicResolver resolver;
    private final Class<?> rdfClass;

    // to extend how the invocation handler retrieves types
    // add methods to GETTERS or LIST_GETTERS
    private static final Map<Class<?>, BiFunction<RdfProxy, String, ?>> GETTERS = Map.ofEntries(
            Map.entry(String.class,           InvocationHandlerUtils::getString),
            Map.entry(OffsetDateTime.class,   InvocationHandlerUtils::getOffsetDatetime),
            Map.entry(Integer.class,          InvocationHandlerUtils::getInt),
            Map.entry(int.class,              InvocationHandlerUtils::getInt),
            Map.entry(Boolean.class,          InvocationHandlerUtils::getBoolean),
            Map.entry(Quad.class,             InvocationHandlerUtils::getQuad),
            Map.entry(RdfProxy.class,         InvocationHandlerUtils::getRdfProxy),
            Map.entry(IRI.class,              InvocationHandlerUtils::getIri),
            Map.entry(URI.class,              InvocationHandlerUtils::getUri));

    private static final Map<Class<?>, BiFunction<RdfProxy, String, ?>> LIST_GETTERS = Map.of(
            String.class,    InvocationHandlerUtils::getStrings,
            Quad.class,      InvocationHandlerUtils::getQuads,
            RdfProxy.class,  InvocationHandlerUtils::getRdfProxies,
            IRI.class,       InvocationHandlerUtils::getIris,
            URI.class,       InvocationHandlerUtils::getUris);

    RdfProxyInvocationHandler(RdfProxy proxy, DynamicResolver resolver, Class<?> rdfClass) {
        this.proxy = proxy;
        this.resolver = resolver;
        this.rdfClass = rdfClass;
    }

    @Override
    public Object invoke(Object proxyInstance, Method method, Object[] args) throws Throwable {
        if(isId(method)) {
            return getId(method);
        }
        else if(isToString(method)) {
            return toStringValue();
        }
        else if(isEquals(method)) {
            return isEqualTo(proxyInstance, args[0]);
        }
        else if(isHashCode(method)) {
            return computeHashCode(proxyInstance);
        }
        else if(isValidate(method)) {
            validate(proxyInstance);
            return null;
        }
        else if(isValidationResult(method)) {
            return collectValidation(proxyInstance);
        }
        else if(isRdfProxy(method)) {
            return getRdfProxy(method);
        }
        else if(isSetter(method)) {
            setFromPredicate(method, args[0]);
            return null;
        }
        else if(isPredicate(method)) {
            return getFromPredicate(method);
        }
        else if(method.isDefault()) {
            return InvocationHandler.invokeDefault(proxyInstance, method, args);
        }
        else {
            throw new IllegalStateException("Method %s is missing a predicate or id annotation".formatted(method));
        }
    }

    private boolean isId(Method method) {
        return method.isAnnotationPresent(Id.class);
    }

    private boolean isToString(Method method) {
        return method.getName().equals("toString") &&
               method.getReturnType().equals(String.class) &&
               method.getParameterCount() == 0;
    }

    private boolean isEquals(Method method) {
        return method.getName().equals("equals") &&
                method.getReturnType().equals(Boolean.TYPE) &&
                method.getParameterCount() == 1;
    }

    private boolean isHashCode(Method method) {
        return method.getName().equals("hashCode") &&
                method.getReturnType().equals(Integer.TYPE) &&
                method.getParameterCount() == 0;
    }

    private boolean isValidate(Method method) {
        return method.getName().equals("validate") &&
                method.getReturnType().equals(Void.TYPE) &&
                method.getParameterCount() == 0;
    }

    private boolean isValidationResult(Method method) {
        return method.getName().equals("validationResult") &&
                method.getReturnType().equals(ValidationResult.class) &&
                method.getParameterCount() == 0;
    }

    private boolean isRdfProxy(Method method) {
        if (method.isAnnotationPresent(org.hypersona.sdk.rdf.annotation.RdfProxy.class)) return true;
        for (Class<?> iface : method.getDeclaringClass().getInterfaces()) {
            try {
                Method superMethod = iface.getMethod(method.getName(), method.getParameterTypes());
                if (superMethod.isAnnotationPresent(org.hypersona.sdk.rdf.annotation.RdfProxy.class)) return true;
            } catch (NoSuchMethodException ignored) {}
        }
        return false;
    }

    private boolean isPredicate(Method method) {
        return method.isAnnotationPresent(Predicate.class);
    }

    private boolean isSetter(Method method) {
        return isPredicate(method) &&
               method.getParameterCount() == 1 &&
               method.getReturnType().equals(Void.TYPE);
    }

    private boolean isPredicateGetter(Method method) {
        return isPredicate(method) && method.getParameterCount() == 0;
    }

    private boolean isDataBinding(Method method) {
        return isId(method) || isPredicateGetter(method) || isRdfProxy(method);
    }

    private List<Method> getDataBindingMethods() {
        return Arrays.stream(rdfClass.getMethods())
                .filter(this::isDataBinding)
                .toList();
    }

    private Object getId(Method method) {
        if(method.getReturnType().equals(String.class)) {
            return proxy.getId();
        }
        else if(method.getReturnType().equals(Resource.class)) {
            return proxy.getIdResource();
        }
        throw new IllegalStateException("Incorrect return type for method %s, expected is a String or a Resource".formatted(method));
    }

    private String toStringValue() {
        return proxy.toString();
    }

    private Boolean isEqualTo(Object proxyInstance, Object other) throws InvocationTargetException, IllegalAccessException {
        if(!proxyInstance.getClass().equals(other.getClass())) {
            return false;
        }

        for(var method : getDataBindingMethods()) {
            if(!Objects.equals(method.invoke(proxyInstance), method.invoke(other))) {
                return false;
            }
        }

        return true;
    }

    private int computeHashCode(Object proxyInstance) {
        return Arrays.hashCode(getDataBindingMethods().stream().map(m -> {
            try {
                return m.invoke(proxyInstance);
            } catch (IllegalAccessException | InvocationTargetException ex) {
                throw new IllegalStateException("Failed to compute hashCode for proxy due to exceptions thrown by data binding method: %s".formatted(m.getName()), ex);
            }
        }).toArray());
    }

    private void validate(Object proxyInstance) {
        var result = collectValidation(proxyInstance);
        if (result.isInvalid()) {
            throw new InvalidRdfProxyException(result);
        }
    }

    private ValidationResult collectValidation(Object proxyInstance) {
        var accumulated = ValidationResult.valid();
        for (var method : getDataBindingMethods()) {
            Object value;
            try {
                value = method.invoke(proxyInstance);
            } catch (InvocationTargetException ex) {
                var error = new ValidationError(
                        bindingName(method),
                        "Value could not be parsed",
                        ErrorKind.UNPARSEABLE,
                        ex.getCause());
                accumulated = accumulated.merge(ValidationResult.invalid(List.of(error)));
                continue;
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException("Failed to invoke binding method " + method.getName(), ex);
            }

            if (value == null) {
                var error = new ValidationError(
                        bindingName(method),
                        "Value is missing",
                        ErrorKind.MISSING,
                        null);
                accumulated = accumulated.merge(ValidationResult.invalid(List.of(error)));
            } else {
                var returnType = method.getReturnType();
                if (isProxy(returnType)) {
                    var subResult = collectValidationForSubproxy(value, returnType);
                    accumulated = accumulated.merge(subResult.withPathPrefix(bindingName(method) + "."));
                } else if (isProxyList(method)) {
                    var genericType = getGenericType(method);
                    var items = (List<?>) value;
                    for (int i = 0; i < items.size(); i++) {
                        var subResult = collectValidationForSubproxy(items.get(i), genericType);
                        accumulated = accumulated.merge(subResult.withPathPrefix(bindingName(method) + "[" + i + "]."));
                    }
                }
            }
        }
        return accumulated;
    }

    private ValidationResult collectValidationForSubproxy(Object subproxy, Class<?> type) {
        if (Proxy.isProxyClass(subproxy.getClass())) {
            var handler = Proxy.getInvocationHandler(subproxy);
            if (handler instanceof RdfProxyInvocationHandler rdfHandler) {
                return rdfHandler.collectValidation(subproxy);
            }
        }
        // fallback: reflective path — prefer validationResult(), then validate()
        try {
            var resultMethod = type.getMethod("validationResult");
            if (isValidationResult(resultMethod)) {
                return (ValidationResult) resultMethod.invoke(subproxy);
            }
        } catch (NoSuchMethodException ignored) {
            // no validationResult() — try validate()
        } catch (InvocationTargetException | IllegalAccessException ex) {
            throw new IllegalStateException("Failed to call validationResult() on sub-proxy", ex);
        }
        try {
            var validateMethod = type.getMethod("validate");
            if (isValidate(validateMethod)) {
                validateMethod.invoke(subproxy);
            }
        } catch (InvocationTargetException ex) {
            if (ex.getCause() instanceof InvalidRdfProxyException ipe) {
                return ipe.getResult();
            }
            throw new IllegalStateException("BUG: validate method threw unexpected exception", ex);
        } catch (NoSuchMethodException | IllegalAccessException ignored) {
            // no validate() either — nothing to validate
        }
        return ValidationResult.valid();
    }

    private String bindingName(Method method) {
        return method.getName();
    }

    private Object getRdfProxy(Method method) {
        if(method.getReturnType().equals(RdfProxy.class)) {
            return proxy;
        }
        throw new IllegalStateException("Incorrect return type for method %s, expected is a RdfProxy".formatted(method));
    }

    RdfProxy getProxyInstance() {
        return proxy;
    }

    private void setFromPredicate(Method method, Object value) {
        if (!(proxy instanceof MutableRdfProxy mutableProxy)) {
            throw new UnsupportedOperationException(
                    "Cannot call setter on a read-only proxy. Use asMutable() to create a mutable proxy.");
        }

        var predicate = getPredicate(method);
        var predicateIri = SimpleValueFactory.getInstance().createIRI(predicate);
        var subject = proxy.getIdResource();
        var paramType = method.getParameterTypes()[0];

        if (value == null) {
            mutableProxy.setLiteral(subject, predicateIri, null);
        } else if (paramType.isAssignableFrom(List.class)) {
            setListValue(mutableProxy, subject, predicateIri, (List<?>) value, method);
        } else if (isProxy(paramType)) {
            setProxyValue(mutableProxy, subject, predicateIri, value);
        } else if (value instanceof IRI iriValue) {
            mutableProxy.setResource(subject, predicateIri, iriValue);
        } else if (value instanceof URI uriValue) {
            mutableProxy.setResource(subject, predicateIri, SimpleValueFactory.getInstance().createIRI(uriValue.toString()));
        } else if (value instanceof Enum<?> enumValue && EnumRdfValueResolver.isRdfEnum(paramType)) {
            mutableProxy.setResource(subject, predicateIri, EnumRdfValueResolver.toIri(enumValue));
        } else {
            mutableProxy.setLiteral(subject, predicateIri, value);
        }
    }

    private void setListValue(MutableRdfProxy mutableProxy, Resource subject, IRI predicateIri, List<?> values, Method method) {
        var genericType = getGenericParameterType(method);
        if (genericType == null || isLiteral(genericType)) {
            mutableProxy.setLiterals(subject, predicateIri, values);
            return;
        }

        var model = mutableProxy.getModel();
        var vf = SimpleValueFactory.getInstance();
        model.remove(subject, predicateIri, null);
        for (Object item : values) {
            if (item == null) continue;
            if (isProxy(genericType)) {
                var handler = getProxyHandler(item);
                if (handler != null) {
                    var nested = handler.getProxyInstance();
                    model.add(subject, predicateIri, nested.getIdResource());
                    mutableProxy.mergeModel(nested.getModel());
                }
            } else if (item instanceof Enum<?> enumValue) {
                model.add(subject, predicateIri, EnumRdfValueResolver.toIri(enumValue));
            } else if (item instanceof IRI iriItem) {
                model.add(subject, predicateIri, iriItem);
            } else if (item instanceof URI uriItem) {
                model.add(subject, predicateIri, vf.createIRI(uriItem.toString()));
            }
        }
    }

    private void setProxyValue(MutableRdfProxy mutableProxy, Resource subject, IRI predicateIri, Object value) {
        var handler = getProxyHandler(value);
        if (handler != null) {
            var nestedProxy = handler.getProxyInstance();
            mutableProxy.setResource(subject, predicateIri, nestedProxy.getIdResource());
            mutableProxy.mergeModel(nestedProxy.getModel());
        }
    }

    private static RdfProxyInvocationHandler getProxyHandler(Object proxyInstance) {
        if (Proxy.isProxyClass(proxyInstance.getClass())) {
            var handler = Proxy.getInvocationHandler(proxyInstance);
            if (handler instanceof RdfProxyInvocationHandler rdfHandler) {
                return rdfHandler;
            }
        }
        return null;
    }

    private Class<?> getGenericParameterType(Method method) {
        var genericType = method.getGenericParameterTypes()[0];
        if (genericType instanceof ParameterizedType parameterized) {
            var typeArg = parameterized.getActualTypeArguments()[0];
            if (typeArg instanceof Class<?> cls) {
                return cls;
            }
        }
        return null;
    }

    private Object getFromPredicate(Method method) {
        var predicate = getPredicate(method);
        var graphRef = method.getAnnotation(Predicate.class).graph();
        if(isList(method)) {
            return createList(predicate, method, graphRef);
        }
        if(isOptional(method)) {
            return createOptionalValue(predicate, getGenericType(method), graphRef);
        }

        return createValue(predicate, method.getReturnType(), graphRef);
    }

    private String getPredicate(Method method) {
        return Optional.ofNullable(method.getAnnotation(Predicate.class))
                       .map(Predicate::value)
                       .map(resolver::resolve)
                       .orElseThrow(() -> new IllegalArgumentException("No Predicate annotation found on method " + method));
    }

    private boolean isList(Method method) {
        return isReturnType(List.class, method);
    }

    private boolean isOptional(Method method) {
        return isReturnType(Optional.class, method);
    }

    private boolean isProxyList(Method method) {
        var type = method.getReturnType();
        if(type.isAssignableFrom(List.class)) {
            return getGenericType(method).isAnnotationPresent(Rdf.class);
        }
        return false;
    }

    private boolean isProxy(Class<?> type) {
        return type.isAnnotationPresent(Rdf.class);
    }

    private boolean isEnum(Class<?> type) {
        return EnumRdfValueResolver.isRdfEnum(type);
    }

    private boolean isLiteral(Class<?> type) {
        return !isProxy(type) && !isEnum(type)
                && !IRI.class.isAssignableFrom(type) && !URI.class.isAssignableFrom(type);
    }

    private boolean isReturnType(Class<?> cl, Method method) {
        return method.getReturnType().isAssignableFrom(cl);
    }

    private Class<?> getGenericType(Method method) {
        var genericType = (ParameterizedType) method.getGenericReturnType();
        return (Class<?>) genericType.getActualTypeArguments()[0];
    }

    private Object createListProxy(String predicate, Method method, boolean graphRef) {
        var proxyType = getGenericType(method);
        if (graphRef) {
            var predIri = SimpleValueFactory.getInstance().createIRI(predicate);
            return InvocationHandlerUtils.getListIds(proxy, predicate)
                    .stream()
                    .map(id -> new SubModelBuilder(proxy.getModel(), proxy.getIdResource())
                            .predicate(predIri)
                            .object(id)
                            .graphRef(true)
                            .build())
                    .map(r -> r.as(proxyType))
                    .toList();
        }
        return InvocationHandlerUtils.getListIds(proxy, predicate)
                                     .stream()
                                     .map(proxy::subModelReaderById)
                                     .map(r -> r.as(proxyType))
                                     .toList();
    }

    private Object createProxy(String predicate, Class<?> returnType, boolean graphRef) {
        return Optional.of(proxy.subModelReaderByPredicate(predicate, graphRef))
                       .filter(RdfProxy::hasStatements)
                       .map(r -> r.as(returnType, resolver))
                       .orElse(null);
    }

    private Optional<?> createOptionalProxy(String predicate, Class<?> returnType, boolean graphRef) {
        return Optional.of(proxy.subModelReaderByPredicate(predicate, graphRef))
                .filter(RdfProxy::hasStatements)
                .flatMap(r -> r.asOptional(returnType, resolver));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Object createList(String predicate, Method method, boolean graphRef) {
        var type = getGenericType(method);
        if(isProxyList(method)) {
            return createListProxy(predicate, method, graphRef);
        }
        if(isEnum(type)) {
            return InvocationHandlerUtils.getEnums(proxy, predicate, (Class) type);
        }
        return getListGetterFunction(type).apply(proxy, predicate);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Object createValue(String predicate, Class<?> returnType, boolean graphRef) {
        if(isProxy(returnType)) {
            return createProxy(predicate, returnType, graphRef);
        }
        if(returnType == RdfProxy.class && graphRef) {
            return proxy.subModelReaderByPredicate(predicate, true);
        }
        if(isEnum(returnType)) {
            return InvocationHandlerUtils.getEnum(proxy, predicate, (Class) returnType);
        }
        return getGetterFunction(returnType).apply(proxy, predicate);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Optional<?> createOptionalValue(String predicate, Class<?> returnType, boolean graphRef) {
        if(isProxy(returnType)) {
            return createOptionalProxy(predicate, returnType, graphRef);
        }
        if(isEnum(returnType)) {
            return Optional.ofNullable(InvocationHandlerUtils.getEnum(proxy, predicate, (Class) returnType));
        }
        return Optional.ofNullable(getGetterFunction(returnType).apply(proxy, predicate));
    }

    private BiFunction<RdfProxy, String, ?> getListGetterFunction(Class<?> cls) {
        return Optional.ofNullable(LIST_GETTERS.get(cls))
                       .orElseThrow(() -> new IllegalArgumentException("%s has no registered functions to retrieve a list of %s types".formatted(getClass().getSimpleName(), cls)));
    }

    private BiFunction<RdfProxy, String, ?> getGetterFunction(Class<?> cls) {
        return Optional.ofNullable(GETTERS.get(cls))
                       .orElseThrow(() -> new IllegalArgumentException("%s has no registered functions to retrieve %s types".formatted(getClass().getSimpleName(), cls)));
    }

}
