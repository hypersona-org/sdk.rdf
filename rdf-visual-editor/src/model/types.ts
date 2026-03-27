/** TypeScript interfaces mirroring the Java HSD ontology proxy model. */

export interface HsdProperty {
  id: string          // IRI of the hsd:Property resource
  name: string        // Resolved display name
  pathIri?: string    // hsd:path — predicate IRI
  datatype?: string   // hsd:datatype — XSD type IRI (for literals)
  nodeShapeRef?: string    // hsd:nodeShape — reference to another shape IRI
  enumerationRef?: string  // hsd:enumeration — reference to an enumeration IRI
  uri: boolean        // hsd:uri — external URI reference flag
  minCount?: number   // hsd:minCount
  maxCount?: number   // hsd:maxCount
}

export interface HsdShape {
  id: string                  // IRI of the hsd:Shape resource
  name: string                // Resolved display name
  targetClass?: string        // hsd:targetClass IRI
  jsonLdContexts: string[]    // hsd:jsonLdContext URIs
  extendsShape?: string       // hsd:extends — parent shape IRI
  properties: HsdProperty[]
}

export interface HsdMember {
  id: string    // IRI of the member resource
  name: string  // Resolved display name
}

export interface HsdEnumeration {
  id: string    // IRI of the hsd:Enumeration resource
  name: string  // Resolved display name
  members: HsdMember[]
}

/** Helpers — mirrors HsdPropertyDef default methods. */
export function isRequired(p: HsdProperty): boolean {
  return (p.minCount ?? 0) >= 1
}

export function isMultiValued(p: HsdProperty): boolean {
  return p.maxCount === undefined || p.maxCount === -1 || p.maxCount > 1
}

export function isLiteral(p: HsdProperty): boolean {
  return !!p.datatype
}

export function isNestedShape(p: HsdProperty): boolean {
  return !!p.nodeShapeRef
}

export function isEnumeration(p: HsdProperty): boolean {
  return !!p.enumerationRef
}

/** Return a short cardinality label. */
export function cardinalityLabel(p: HsdProperty): string {
  if (isMultiValued(p)) return 'list'
  if (isRequired(p)) return 'required'
  return 'optional'
}
