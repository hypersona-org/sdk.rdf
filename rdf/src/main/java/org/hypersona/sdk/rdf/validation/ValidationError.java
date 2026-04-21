package org.hypersona.sdk.rdf.validation;

import java.io.Serializable;

public record ValidationError(
        String path,
        String message,
        ErrorKind kind,
        Throwable cause
) implements Serializable {}
