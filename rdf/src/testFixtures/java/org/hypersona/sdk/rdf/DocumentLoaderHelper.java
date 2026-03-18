package org.hypersona.sdk.rdf;

import com.apicatalog.jsonld.loader.DocumentLoader;

import org.hypersona.sdk.rdf.jsonld.ResourceDocumentLoader;

public class DocumentLoaderHelper {

    public static ResourceDocumentLoader createTestInstance() {
        return DocumentLoaderHelper.createTestInstance(null); // default no fallback, let's have test fail if context is not included
    }

    public static ResourceDocumentLoader createTestInstance(DocumentLoader fallback) {
        return new ResourceDocumentLoader(
                "/jsonld-context",
                ResourceDocumentLoader.buildMapping(
                    ContextUris.CID_V1, "cid-v1.jsonld",
                    ContextUris.SCHEMA_ORG, "schema-org.jsonld",
                    ContextUris.CREDENTIALS_V2, "credentials-v2.jsonld",
                    ContextUris.CREDENTIALS_EXAMPLES_V2, "credentials-examples-v2.jsonld"),
                fallback);
    }

}
