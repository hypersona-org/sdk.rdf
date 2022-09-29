package org.hypersona.sdk.rdf.reader;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.time.OffsetDateTime;

import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class StatementQuadTest {
    private static final ValueFactory valueFactory = SimpleValueFactory.getInstance();
    
    @Nested
    class GetSubject {
        
        @Test
        void isSubject() {
            var quad = quad("uri:subject", "uri:predicate", "object");
            
            var result = quad.getSubject();
            
            assertThat(result, is(equalTo(quad.getSubject())));
        }
        
    }

    @Nested
    class GetString {
        
        @Test
        void isObjectStringValue() {
            var quad = quad("uri:subject", "uri:predicate", "object");
            
            var result = quad.getString();
            
            assertThat(result, is(equalTo("object")));
        }
        
    }
    
    @Nested
    class GetLang {
        
        @Test
        void isEmpty_whenNoLiteral() {
            var quad = quad("uri:subject", "uri:predicate", valueFactory.createBNode());
            
            var result = quad.getLanguage();
            
            assertThat(result.isEmpty(), is(true));
        }
        
        @Test
        void isEmpty_whenNoLangDefined() {
            var quad = quad("uri:subject", "uri:predicate", "no-lang");
            
            var result = quad.getLanguage();
            
            assertThat(result.isEmpty(), is(true));
        }
        
        @Test
        void isLang() {
            var quad = quad("uri:subject", "uri:predicate", valueFactory.createLiteral("with-lang", "nl"));
            
            var result = quad.getLanguage();
            
            assertAll(
                    () -> assertThat(result.isPresent(), is(true)),
                    () -> assertThat(result.get(), is(equalTo("nl"))));
        }
        
    }
    
    @Nested
    class GetDateTime {
        
        @Test
        void isObjectValueAsOffsetDateTime() {
            var date = OffsetDateTime.now();
            var quad = quad("uri:subject", "uri:predicate", date);
            
            var result = quad.getDateTime();

            assertThat(result, is(equalTo(date)));
        }
        
    }
    
    @Nested
    class GetObject {
        
        @Test
        void isStatementObject() {
            var statement = statement("uri:subject", "uri:predicate", "object");
            var quad = quad(statement);
            
            var result = quad.getObject();
            
            assertThat(result, is(equalTo(statement.getObject())));
        }
        
    }
    
    @Nested
    class GetInt {
        
        @Test
        void isIntValueOfObject() {
            var quad = quad("uri:subject", "uri:predicate", "1234");
            
            var result = quad.getInt();
            
            assertThat(result, is(equalTo(1234)));
        }
        
    }
    
    private StatementQuad quad(String subject, String predicate, Object object) {
        return quad(statement(subject, predicate, object));
    }
    
    private StatementQuad quad(Statement statement) {
        return new StatementQuad(statement);
    }
    
    private Statement statement(String subject, String predicate, Object object) {
        return new ModelBuilder()
                .add(subject, valueFactory.createIRI(predicate), object)
                .build()
                .stream()
                .findFirst()
                .get();
    }
}
