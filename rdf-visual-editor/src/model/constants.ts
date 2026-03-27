/** Mirrors HsdVocabulary.java — all IRI constants for the HSD ontology. */

export const HSD_NAMESPACE = 'https://hypersona.org/sdk/domain#'

export const HSD = {
  NAMESPACE: HSD_NAMESPACE,
  // Classes
  SHAPE: HSD_NAMESPACE + 'Shape',
  PROPERTY_CLASS: HSD_NAMESPACE + 'Property',
  ENUMERATION: HSD_NAMESPACE + 'Enumeration',
  // Shape properties
  TARGET_CLASS: HSD_NAMESPACE + 'targetClass',
  PROPERTY: HSD_NAMESPACE + 'property',
  JSON_LD_CONTEXT: HSD_NAMESPACE + 'jsonLdContext',
  EXTENDS: HSD_NAMESPACE + 'extends',
  NAME: HSD_NAMESPACE + 'name',
  // Property properties
  PATH: HSD_NAMESPACE + 'path',
  DATATYPE: HSD_NAMESPACE + 'datatype',
  NODE_SHAPE: HSD_NAMESPACE + 'nodeShape',
  ENUMERATION_REF: HSD_NAMESPACE + 'enumeration',
  URI: HSD_NAMESPACE + 'uri',
  MIN_COUNT: HSD_NAMESPACE + 'minCount',
  MAX_COUNT: HSD_NAMESPACE + 'maxCount',
  // Enumeration properties
  MEMBER: HSD_NAMESPACE + 'member',
}

export const RDF_TYPE = 'http://www.w3.org/1999/02/22-rdf-syntax-ns#type'
export const RDFS_LABEL = 'http://www.w3.org/2000/01/rdf-schema#label'

export const XSD_NAMESPACE = 'http://www.w3.org/2001/XMLSchema#'
export const XSD = {
  STRING: XSD_NAMESPACE + 'string',
  INTEGER: XSD_NAMESPACE + 'integer',
  INT: XSD_NAMESPACE + 'int',
  DATE_TIME: XSD_NAMESPACE + 'dateTime',
  BOOLEAN: XSD_NAMESPACE + 'boolean',
}

/** Human-readable labels for XSD types. */
export const XSD_LABELS: Record<string, string> = {
  [XSD.STRING]: 'string',
  [XSD.INTEGER]: 'integer',
  [XSD.INT]: 'int',
  [XSD.DATE_TIME]: 'dateTime',
  [XSD.BOOLEAN]: 'boolean',
}

/** Extract the local name (fragment after # or last segment after /) from an IRI. */
export function localName(iri: string): string {
  const hashIdx = iri.lastIndexOf('#')
  if (hashIdx !== -1) return iri.slice(hashIdx + 1)
  const slashIdx = iri.lastIndexOf('/')
  if (slashIdx !== -1) return iri.slice(slashIdx + 1)
  return iri
}
