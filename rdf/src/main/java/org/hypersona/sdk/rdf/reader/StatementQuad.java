package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;

import java.time.OffsetDateTime;
import java.util.Optional;

public record StatementQuad(Statement statement) implements Quad {

    @Override
    public Resource getSubject() {
        return statement.getSubject();
    }

    @Override
    public String getString() {
        return statement.getObject() // object cannot be null
                .stringValue();
    }

    @Override
    public Optional<String> getLanguage() {
        if (statement.getObject() instanceof Literal literal) {
            return literal.getLanguage();
        } else {
            return Optional.empty();
        }
    }

    @Override
    public OffsetDateTime getDateTime() {
        return OffsetDateTime.parse(getString());
    }

    @Override
    public Value getObject() {
        return statement.getObject();
    }

    @Override
    public int getInt() {
        return Integer.parseInt(getString());
    }

    @Override
    public boolean getBoolean() {
        return Boolean.parseBoolean(getString());
    }

}
