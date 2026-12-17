package org.hypersona.sdk.rdf.proxy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.junit.jupiter.api.Test;

/**
 * A property typed {@link Value} holds any RDF value: a string, an IRI or a literal of any datatype (an ODRL
 * {@code rightOperand}, say). The getter returns the value as it is in the model and the setter writes it unchanged.
 */
class RdfProxyAnyValueTest {

    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();
    private static final IRI OPERAND = VF.createIRI("uri:operand");
    private static final Value TEXT = VF.createLiteral("todo");
    private static final Value LINK = VF.createIRI("https://example.org/shapes#Todo");
    private static final Value MOMENT = VF.createLiteral("2027-01-01T00:00:00Z", XSD.DATETIME);

    @Rdf
    interface Constraint extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:operand") Value getOperand();
        @Predicate("uri:operand") void setOperand(Value operand);
    }

    @Rdf
    interface OptionalConstraint extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:operand") Optional<Value> getOperand();
        @Predicate("uri:operand") void setOperand(Value operand);
    }

    @Rdf
    interface ManyOperands extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:operand") List<Value> getOperands();
        @Predicate("uri:operand") void setOperands(List<Value> operands);
    }

    @Test
    void aSingleValueIsWrittenAndReadBackAsItIs() {
        for (var value : List.of(TEXT, LINK, MOMENT)) {
            var constraint = RdfProxy.create(Constraint.class, "urn:ex:c");

            constraint.setOperand(value);

            assertThat(constraint.getOperand()).isEqualTo(value);
            assertThat(model(constraint).filter(null, OPERAND, null).objects()).containsExactly(value);
        }
    }

    @Test
    void settingAgainReplacesTheValueWhateverItsKind() {
        var constraint = RdfProxy.create(Constraint.class, "urn:ex:c");

        constraint.setOperand(LINK);
        constraint.setOperand(MOMENT);
        constraint.setOperand(LINK);

        assertThat(model(constraint).filter(null, OPERAND, null).objects()).containsExactly(LINK);
    }

    @Test
    void anOptionalValueIsEmptyUntilSetAndAfterNull() {
        var constraint = RdfProxy.create(OptionalConstraint.class, "urn:ex:c");
        assertThat(constraint.getOperand()).isEmpty();

        constraint.setOperand(MOMENT);
        assertThat(constraint.getOperand()).contains(MOMENT);

        constraint.setOperand(null);
        assertThat(constraint.getOperand()).isEmpty();
    }

    @Test
    void aListHoldsValuesOfEveryKindTogether() {
        var constraint = RdfProxy.create(ManyOperands.class, "urn:ex:c");

        constraint.setOperands(List.of(TEXT, LINK, MOMENT));

        assertThat(constraint.getOperands()).containsExactlyInAnyOrder(TEXT, LINK, MOMENT);
        assertThat(model(constraint).filter(null, OPERAND, null).objects())
                .containsExactlyInAnyOrder(TEXT, LINK, MOMENT);
    }

    private static org.eclipse.rdf4j.model.Model model(Object proxy) {
        return RdfProxy.fromProxy(proxy).orElseThrow().getModel();
    }
}
