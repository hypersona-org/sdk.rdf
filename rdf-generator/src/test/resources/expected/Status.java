package com.example.domain;

import org.hypersona.sdk.rdf.proxy.annotations.RdfEnum;
import org.hypersona.sdk.rdf.proxy.annotations.RdfValue;

@RdfEnum("https://example.org/ontology#")
public enum Status {
    @RdfValue("https://example.org/ontology#Active")
    ACTIVE,

    @RdfValue("https://example.org/ontology#Inactive")
    INACTIVE
}
