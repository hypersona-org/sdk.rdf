package org.hypersona.sdk.rdf.generator.vocabulary;

/**
 * Constants for the Hypersona SDK Domain vocabulary ({@code hsd:}).
 * <p>
 * This vocabulary defines a language-agnostic schema for describing domain objects
 * as RDF shapes, which can be projected into code (Java interfaces, etc.) and
 * JSON-LD contexts by generators.
 *
 * @see <a href="https://hypersona.org/sdk/domain#">hsd: namespace</a>
 */
public final class HsdVocabulary {

    private HsdVocabulary() {}

    /** Namespace IRI for the Hypersona SDK Domain vocabulary. */
    public static final String NAMESPACE = "https://hypersona.org/sdk/domain#";

    /** Preferred prefix. */
    public static final String PREFIX = "hsd";

    // ── Classes ──────────────────────────────────────────────────────────

    /** A domain object shape. */
    public static final String SHAPE = NAMESPACE + "Shape";

    /** A property definition within a shape. */
    public static final String PROPERTY_CLASS = NAMESPACE + "Property";

    /** A closed set of named values. */
    public static final String ENUMERATION = NAMESPACE + "Enumeration";

    // ── Shape properties ─────────────────────────────────────────────────

    /** The {@code rdf:type} IRI this shape represents. */
    public static final String TARGET_CLASS = NAMESPACE + "targetClass";

    /** Links a shape to its property definitions. */
    public static final String PROPERTY = NAMESPACE + "property";

    /** JSON-LD context URI(s) for a shape (repeatable). */
    public static final String JSON_LD_CONTEXT = NAMESPACE + "jsonLdContext";

    /** Shape inheritance — this shape extends another. */
    public static final String EXTENDS = NAMESPACE + "extends";

    /** Explicit name override for generated type or accessor. */
    public static final String NAME = NAMESPACE + "name";

    /**
     * The name of an icon for a shape or a package, as a plain string literal (for example {@code "tasks"}).
     * The vocabulary does not fix the names: the application that shows the icon keeps the list it accepts.
     * Not projected into generated code, contexts or schemas.
     */
    public static final String ICON = NAMESPACE + "icon";

    // ── Property properties ──────────────────────────────────────────────

    /** The predicate IRI for a property. */
    public static final String PATH = NAMESPACE + "path";

    /** XSD datatype IRI for a literal property. */
    public static final String DATATYPE = NAMESPACE + "datatype";

    /** Reference to another shape (embedded/nested). */
    public static final String NODE_SHAPE = NAMESPACE + "nodeShape";

    /** Reference to an enumeration. */
    public static final String ENUMERATION_REF = NAMESPACE + "enumeration";

    /** Marker: property holds an external URI reference (not embedded). */
    public static final String URI = NAMESPACE + "uri";

    /**
     * The class a resource that an {@link #URI} property links to has, like SHACL's {@code sh:class}
     * (repeatable: the link may point to a resource of any of them). Nothing checks it on write: it tells
     * tools, agents and readers what a link is, not only that it is an address.
     */
    public static final String LINK_CLASS = NAMESPACE + "class";

    /**
     * Marker: property holds any RDF value, an IRI or a literal of any datatype (for example an ODRL
     * {@code rightOperand}). It wins over {@code hsd:datatype} and {@code hsd:uri}.
     */
    public static final String ANY_VALUE = NAMESPACE + "anyValue";

    /**
     * Declares a property as a polymorphic union: a repeatable reference to each
     * permitted member shape. Mutually exclusive with {@link #NODE_SHAPE}; if both
     * are present, {@code hsd:oneOf} takes precedence.
     */
    public static final String ONE_OF = NAMESPACE + "oneOf";

    /** Minimum cardinality (0 = optional, 1+ = required). */
    public static final String MIN_COUNT = NAMESPACE + "minCount";

    /** Maximum cardinality (1 = single value, &gt;1 or absent = multi-valued). */
    public static final String MAX_COUNT = NAMESPACE + "maxCount";

    /** The fewest characters (Unicode code points) a literal of the property has: one non-negative integer. */
    public static final String MIN_LENGTH = NAMESPACE + "minLength";

    /**
     * How the property is searched: {@code "value"} (by its whole value, or a range of a date or a number) or
     * {@code "text"} (by the words in it). A property without it is not meant for a search index.
     */
    public static final String SEARCHABLE = NAMESPACE + "searchable";

    // ── Enumeration properties ───────────────────────────────────────────

    /** A member value of an enumeration (repeatable). */
    public static final String MEMBER = NAMESPACE + "member";

    // ── Package class and properties ─────────────────────────────────────

    /** A distributable bundle of shapes and enumerations. */
    public static final String PACKAGE         = NAMESPACE + "Package";

    /** Short identifier for a package (slug). */
    public static final String SLUG            = NAMESPACE + "slug";

    /** Version string for a package. */
    public static final String PACKAGE_VERSION = NAMESPACE + "packageVersion";

    /** Links a package to the shapes and enumerations it contains. */
    public static final String CONTAINS        = NAMESPACE + "contains";

    /** Links a package to another package it depends on. */
    public static final String DEPENDS_ON      = NAMESPACE + "dependsOn";

    /** The owner URI for a package. */
    public static final String PACKAGE_OWNER   = NAMESPACE + "packageOwner";

    // ── Standard RDF/RDFS properties used by the vocabulary ──────────────

    public static final String RDFS_LABEL = "http://www.w3.org/2000/01/rdf-schema#label";
    public static final String RDF_TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";

    // ── XSD datatype IRIs ────────────────────────────────────────────────

    public static final String XSD_NAMESPACE = "http://www.w3.org/2001/XMLSchema#";
    public static final String XSD_STRING = XSD_NAMESPACE + "string";
    public static final String XSD_INTEGER = XSD_NAMESPACE + "integer";
    public static final String XSD_INT = XSD_NAMESPACE + "int";
    public static final String XSD_NON_NEGATIVE_INTEGER = XSD_NAMESPACE + "nonNegativeInteger";
    public static final String XSD_DATE_TIME = XSD_NAMESPACE + "dateTime";
    public static final String XSD_BOOLEAN = XSD_NAMESPACE + "boolean";
    public static final String XSD_ANY_URI = XSD_NAMESPACE + "anyURI";
    /** {@code rdf:langString}: a text with a language tag. */
    public static final String RDF_LANG_STRING = "http://www.w3.org/1999/02/22-rdf-syntax-ns#langString";
    /** {@code rdf:JSON}: a JSON value as a literal (JSON-LD 1.1 {@code "@type": "@json"}). */
    public static final String RDF_JSON = "http://www.w3.org/1999/02/22-rdf-syntax-ns#JSON";
}
