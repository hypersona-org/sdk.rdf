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
                        ContextUris.ACCESS_20230315, "access-2023-03-15.jsonld",
                        ContextUris.CONSENT, "consent.jsonld",
                        ContextUris.W3_CREDENTIALS_V1, "credentials-v1.jsonld",
                        ContextUris.DATA_INTEGRITY_V1, "data-integrity-v1.jsonld",
                        ContextUris.INRUPT_CREDENTIALS_V1, "inrupt-credentials-v1.jsonld",
                        ContextUris.REVOCATION_LIST_2020_V1, "revocation-lists-v1.jsonld",
                        ContextUris.SCHEMA_ORG, "schema-org.jsonld",
                        ContextUris.SECURITY_SUITES_ED25519_2020_V1, "security-suites-ed25519-2020-v1.jsonld",
                        ContextUris.STATUS_LIST_2021_V1, "status-list-v1.jsonld"),
                fallback);
    }
    
}
