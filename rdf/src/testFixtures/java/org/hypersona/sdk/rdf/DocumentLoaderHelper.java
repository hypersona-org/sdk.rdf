package org.hypersona.sdk.rdf;

import java.net.URI;
import org.hypersona.sdk.rdf.jsonld.ResourceDocumentLoader;

import java.util.Map;

public class DocumentLoaderHelper {

    public static ResourceDocumentLoader createTestInstance() {
        return ResourceDocumentLoader.fromClasspath(
                DocumentLoaderHelper.class.getClassLoader(),
                "/jsonld-context",
                Map.of(
                    URI.create(ContextUris.CID_V1), "cid-v1.jsonld",
                    URI.create(ContextUris.SCHEMA_ORG), "schema-org.jsonld",
                    URI.create(ContextUris.CREDENTIALS_V2), "credentials-v2.jsonld",
                    URI.create(ContextUris.CREDENTIALS_EXAMPLES_V2), "credentials-examples-v2.jsonld"));
    }

}
