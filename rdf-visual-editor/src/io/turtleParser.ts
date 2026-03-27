/**
 * Client-side Turtle parser using N3.js.
 * Mirrors the logic in OntologyParser.java: find subjects by rdf:type,
 * then extract predicate values.
 */
import { Parser, Store, DataFactory } from 'n3'
import type { Quad, NamedNode } from 'n3'
import type { HsdShape, HsdEnumeration, HsdMember, HsdProperty } from '../model/types'
import { HSD, RDF_TYPE, RDFS_LABEL, XSD } from '../model/constants'

const { namedNode } = DataFactory

export interface ParseResult {
  parsedShapes: HsdShape[]
  parsedEnumerations: HsdEnumeration[]
  detectedNamespace: string | null
}

export async function parseTurtle(text: string): Promise<ParseResult> {
  const store = new Store()
  await new Promise<void>((resolve, reject) => {
    const parser = new Parser()
    const quads: Quad[] = []
    parser.parse(text, (error, quad) => {
      if (error) { reject(error); return }
      if (quad) { quads.push(quad) }
      else { store.addQuads(quads); resolve() }
    })
  })

  const parsedShapes = extractShapes(store)
  const parsedEnumerations = extractEnumerations(store)
  const detectedNamespace = detectPrimaryNamespace(parsedShapes, parsedEnumerations)

  return { parsedShapes, parsedEnumerations, detectedNamespace }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

/** Find all subjects with a given rdf:type IRI. */
function findSubjectsOfType(store: Store, typeIri: string): string[] {
  return store
    .getSubjects(namedNode(RDF_TYPE), namedNode(typeIri), null)
    .filter((t): t is NamedNode => t.termType === 'NamedNode')
    .map(t => t.value)
}

/** Get the first string-valued object for a predicate, or undefined. */
function getString(store: Store, subject: string, predicate: string): string | undefined {
  const objects = store.getObjects(namedNode(subject), namedNode(predicate), null)
  return objects[0]?.value
}

/** Get all string-valued objects for a predicate. */
function getStrings(store: Store, subject: string, predicate: string): string[] {
  return store.getObjects(namedNode(subject), namedNode(predicate), null).map(o => o.value)
}

/** Get the first integer-valued object, or undefined. */
function getInt(store: Store, subject: string, predicate: string): number | undefined {
  const val = getString(store, subject, predicate)
  if (val === undefined) return undefined
  const n = parseInt(val, 10)
  return isNaN(n) ? undefined : n
}

/** Resolve a display name using hsd:name → rdfs:label → IRI local-name fallback. */
function resolveName(store: Store, iri: string): string {
  const hsdName = getString(store, iri, HSD.NAME)
  if (hsdName) return hsdName
  const label = getString(store, iri, RDFS_LABEL)
  if (label) return label
  const hash = iri.lastIndexOf('#')
  if (hash !== -1) return iri.slice(hash + 1)
  const slash = iri.lastIndexOf('/')
  if (slash !== -1) return iri.slice(slash + 1)
  return iri
}

// ── Shapes ────────────────────────────────────────────────────────────────────

function extractShapes(store: Store): HsdShape[] {
  return findSubjectsOfType(store, HSD.SHAPE).map(iri => extractShape(store, iri))
}

function extractShape(store: Store, iri: string): HsdShape {
  const propertyIris = getStrings(store, iri, HSD.PROPERTY)
  const properties = propertyIris.map(pIri => extractProperty(store, pIri))

  return {
    id: iri,
    name: resolveName(store, iri),
    targetClass: getString(store, iri, HSD.TARGET_CLASS),
    jsonLdContexts: getStrings(store, iri, HSD.JSON_LD_CONTEXT),
    extendsShape: getString(store, iri, HSD.EXTENDS),
    properties,
  }
}

function extractProperty(store: Store, iri: string): HsdProperty {
  const uriVal = getString(store, iri, HSD.URI)
  const rawDatatype = getString(store, iri, HSD.DATATYPE)
  // Normalize datatype: strip xsd: prefix if present as compact form
  const datatype = normalizeDatatype(rawDatatype)

  return {
    id: iri,
    name: resolveName(store, iri),
    pathIri: getString(store, iri, HSD.PATH),
    datatype,
    nodeShapeRef: getString(store, iri, HSD.NODE_SHAPE),
    enumerationRef: getString(store, iri, HSD.ENUMERATION_REF),
    uri: uriVal === 'true',
    minCount: getInt(store, iri, HSD.MIN_COUNT),
    maxCount: getInt(store, iri, HSD.MAX_COUNT),
  }
}

/** Normalize XSD datatype IRIs — handle both full and compact forms. */
function normalizeDatatype(raw: string | undefined): string | undefined {
  if (!raw) return undefined
  if (raw.startsWith('http://')) return raw
  // Handle compact xsd:string etc. (N3.js usually returns full IRIs, but just in case)
  const xsdMap: Record<string, string> = {
    string: XSD.STRING,
    integer: XSD.INTEGER,
    int: XSD.INT,
    dateTime: XSD.DATE_TIME,
    boolean: XSD.BOOLEAN,
  }
  const local = raw.includes('#') ? raw.slice(raw.lastIndexOf('#') + 1) : raw
  return xsdMap[local] ?? raw
}

// ── Enumerations ──────────────────────────────────────────────────────────────

function extractEnumerations(store: Store): HsdEnumeration[] {
  return findSubjectsOfType(store, HSD.ENUMERATION).map(iri => extractEnumeration(store, iri))
}

function extractEnumeration(store: Store, iri: string): HsdEnumeration {
  const memberIris = getStrings(store, iri, HSD.MEMBER)
  const members: HsdMember[] = memberIris.map(mIri => ({
    id: mIri,
    name: resolveName(store, mIri),
  }))
  return {
    id: iri,
    name: resolveName(store, iri),
    members,
  }
}

// ── Namespace detection ───────────────────────────────────────────────────────

/** Heuristic: find the most common namespace prefix among shape and enumeration IRIs. */
function detectPrimaryNamespace(shapes: HsdShape[], enums: HsdEnumeration[]): string | null {
  const iris = [...shapes.map(s => s.id), ...enums.map(e => e.id)]
  if (iris.length === 0) return null
  const namespaceCounts = new Map<string, number>()
  for (const iri of iris) {
    const hash = iri.lastIndexOf('#')
    const slash = iri.lastIndexOf('/')
    const nsEnd = hash !== -1 ? hash + 1 : slash !== -1 ? slash + 1 : iri.length
    const ns = iri.slice(0, nsEnd)
    namespaceCounts.set(ns, (namespaceCounts.get(ns) ?? 0) + 1)
  }
  // Return the most common namespace
  let best = ''
  let bestCount = 0
  namespaceCounts.forEach((count, ns) => {
    if (count > bestCount) { best = ns; bestCount = count }
  })
  return best || null
}
