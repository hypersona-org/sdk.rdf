package org.hypersona.sdk.rdf.validation;

public record ValidationError(
        String path,
        String message,
        ErrorKind kind,
        Throwable cause
) {}
