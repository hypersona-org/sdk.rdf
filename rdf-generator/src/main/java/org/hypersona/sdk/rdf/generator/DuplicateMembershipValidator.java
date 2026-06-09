package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdPackage;
import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Validates that no shape or enumeration IRI is claimed by more than one {@code hsd:Package}
 * via {@code hsd:contains}.
 * Each owning package produces one {@code DUPLICATE_MEMBERSHIP}
 * {@link OntologyDiagnostic.Severity#WARNING} per shared member IRI.
 */
class DuplicateMembershipValidator implements OntologyValidator {

    @Override
    public List<OntologyDiagnostic> validate(ParsedOntology ontology, ValidationContext ctx) {
        // member IRI -> list of owning packages (in encounter order)
        Map<String, List<HsdPackage>> memberToOwners = new LinkedHashMap<>();
        for (var pkg : ontology.packages()) {
            if (pkg.getId() == null) continue;  // skip blank-node packages
            for (var memberIri : pkg.contains()) {
                memberToOwners.computeIfAbsent(memberIri, k -> new ArrayList<>()).add(pkg);
            }
        }

        var diagnostics = new ArrayList<OntologyDiagnostic>();
        for (var entry : memberToOwners.entrySet()) {
            String memberIri = entry.getKey();
            List<HsdPackage> owners = entry.getValue();
            if (owners.size() >= 2) {
                for (var ownerPkg : owners) {
                    diagnostics.add(new OntologyDiagnostic(
                            OntologyDiagnostic.Severity.WARNING,
                            "DUPLICATE_MEMBERSHIP",
                            "member '" + memberIri + "' is contained by multiple packages",
                            ownerPkg.getId().toString(),
                            memberIri,
                            ctx.sourceFileFor().apply(ownerPkg)));
                }
            }
        }
        return diagnostics;
    }
}
