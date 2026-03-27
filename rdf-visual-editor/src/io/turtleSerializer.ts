/**
 * Client-side Turtle serializer using N3.js.
 * Converts the in-memory HSD model back to Turtle format.
 */
import { Writer, DataFactory } from 'n3'
import type { HsdShape, HsdEnumeration } from '../model/types'
import { HSD, RDF_TYPE, RDFS_LABEL, XSD_NAMESPACE } from '../model/constants'

const { namedNode, literal, quad: q } = DataFactory

const XSD_INTEGER = XSD_NAMESPACE + 'integer'

/** Standard prefix declarations used in all exports. */
const BASE_PREFIXES = {
  hsd: 'https://hypersona.org/sdk/domain#',
  rdfs: 'http://www.w3.org/2000/01/rdf-schema#',
  xsd: XSD_NAMESPACE,
  rdf: 'http://www.w3.org/1999/02/22-rdf-syntax-ns#',
}

/**
 * Serialize shapes and enumerations to a Turtle string.
 * Uses the N3.js Writer end() callback, which synchronously returns the full result.
 */
export function serializeTurtle(
  shapes: HsdShape[],
  enumerations: HsdEnumeration[],
  baseNamespace: string,
): string {
  const prefixes: Record<string, string> = {
    ...BASE_PREFIXES,
    ex: baseNamespace,
  }

  let result = ''
  const writer = new Writer({ prefixes })

  // ── Write enumerations ────────────────────────────────────────────────────
  for (const enumeration of enumerations) {
    const enumNode = namedNode(enumeration.id)

    writer.addQuad(q(enumNode, namedNode(RDF_TYPE), namedNode(HSD.ENUMERATION)))
    writer.addQuad(q(enumNode, namedNode(RDFS_LABEL), literal(enumeration.name)))

    for (const member of enumeration.members) {
      writer.addQuad(q(enumNode, namedNode(HSD.MEMBER), namedNode(member.id)))
    }

    // Write member labels after the enumeration block
    for (const member of enumeration.members) {
      writer.addQuad(q(namedNode(member.id), namedNode(RDFS_LABEL), literal(member.name)))
    }
  }

  // ── Write shapes ──────────────────────────────────────────────────────────
  for (const shape of shapes) {
    const shapeNode = namedNode(shape.id)

    writer.addQuad(q(shapeNode, namedNode(RDF_TYPE), namedNode(HSD.SHAPE)))
    writer.addQuad(q(shapeNode, namedNode(RDFS_LABEL), literal(shape.name)))

    if (shape.targetClass) {
      writer.addQuad(q(shapeNode, namedNode(HSD.TARGET_CLASS), namedNode(shape.targetClass)))
    }
    for (const ctx of shape.jsonLdContexts) {
      writer.addQuad(q(shapeNode, namedNode(HSD.JSON_LD_CONTEXT), namedNode(ctx)))
    }
    if (shape.extendsShape) {
      writer.addQuad(q(shapeNode, namedNode(HSD.EXTENDS), namedNode(shape.extendsShape)))
    }
    for (const prop of shape.properties) {
      writer.addQuad(q(shapeNode, namedNode(HSD.PROPERTY), namedNode(prop.id)))
    }

    // ── Write properties ──────────────────────────────────────────────────
    for (const prop of shape.properties) {
      const propNode = namedNode(prop.id)

      writer.addQuad(q(propNode, namedNode(RDF_TYPE), namedNode(HSD.PROPERTY_CLASS)))
      writer.addQuad(q(propNode, namedNode(RDFS_LABEL), literal(prop.name)))

      if (prop.pathIri) {
        writer.addQuad(q(propNode, namedNode(HSD.PATH), namedNode(prop.pathIri)))
      }
      if (prop.datatype) {
        writer.addQuad(q(propNode, namedNode(HSD.DATATYPE), namedNode(prop.datatype)))
      }
      if (prop.nodeShapeRef) {
        writer.addQuad(q(propNode, namedNode(HSD.NODE_SHAPE), namedNode(prop.nodeShapeRef)))
      }
      if (prop.enumerationRef) {
        writer.addQuad(q(propNode, namedNode(HSD.ENUMERATION_REF), namedNode(prop.enumerationRef)))
      }
      if (prop.uri) {
        writer.addQuad(q(propNode, namedNode(HSD.URI), literal('true')))
      }
      if (prop.minCount !== undefined) {
        writer.addQuad(
          q(propNode, namedNode(HSD.MIN_COUNT), literal(String(prop.minCount), namedNode(XSD_INTEGER)))
        )
      }
      if (prop.maxCount !== undefined) {
        writer.addQuad(
          q(propNode, namedNode(HSD.MAX_COUNT), literal(String(prop.maxCount), namedNode(XSD_INTEGER)))
        )
      }
    }
  }

  // N3.js end() is synchronous — it invokes the callback immediately with the full result
  writer.end((_err: Error | null, output: string) => {
    result = output
  })

  return result
}
