package com.example.domain;

import org.hypersona.sdk.rdf.annotation.RdfEnum;
import org.hypersona.sdk.rdf.annotation.RdfValue;

@RdfEnum("https://example.org/ontology#")
public enum Status {
    @RdfValue("https://example.org/ontology#Active")
    ACTIVE,

    @RdfValue("https://example.org/ontology#Inactive")
    INACTIVE
}
