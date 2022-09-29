package org.hypersona.sdk.rdf.builder;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LiteralTest {

    @Nested
    class Lang {
        
        @Test
        void createsLiteral() {
            var literal = Literal.lang("value", "lang");
            
            assertAll(
                    () -> assertThat(literal.value(), is(equalTo("value"))),
                    () -> assertThat(literal.lang(), is(equalTo("lang"))),
                    () -> assertThat(literal.datatype(), is(equalTo("http://www.w3.org/1999/02/22-rdf-syntax-ns#langString")))
            );
        }
        
        @Test
        void nullWhenNoValue() {
            var literal = Literal.lang(null, "lang");
            
            assertThat(literal, is(nullValue()));
        }
        
    }
    
    @Nested
    class DataType {

        
        @Test
        void createsLiteral() {
            var literal = Literal.datatype("value", "datatype");
            
            assertAll(
                    () -> assertThat(literal.value(), is(equalTo("value"))),
                    () -> assertThat(literal.lang(), is(nullValue())),
                    () -> assertThat(literal.datatype(), is(equalTo("datatype"))));
        }
        
        @Test
        void nullWhenNoValue() {
            var literal = Literal.datatype(null, "datatype");
            
            assertThat(literal, is(nullValue()));
        }
    }
}
