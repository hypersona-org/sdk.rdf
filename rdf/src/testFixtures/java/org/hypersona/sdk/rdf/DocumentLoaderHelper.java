package org.hypersona.sdk.rdf;

import org.hypersona.sdk.rdf.jsonld.ResourceDocumentLoader;

import java.util.Map;

public class DocumentLoaderHelper {

    public static ResourceDocumentLoader createTestInstance() {
        return ResourceDocumentLoader.fromClasspath(
                DocumentLoaderHelper.class.getClassLoader(),
                "/jsonld-context",
                Map.of(
                    ContextUris.CID_V1, "cid-v1.jsonld",
                    ContextUris.SCHEMA_ORG, "schema-org.jsonld",
                    ContextUris.CREDENTIALS_V2, "credentials-v2.jsonld",
                    ContextUris.CREDENTIALS_EXAMPLES_V2, "credentials-examples-v2.jsonld"));
    }

}
