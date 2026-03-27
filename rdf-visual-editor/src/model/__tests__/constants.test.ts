import { describe, it, expect } from 'vitest'
import { localName, HSD, XSD, RDFS_LABEL, RDF_TYPE, XSD_LABELS } from '../constants'

describe('localName', () => {
  it('extracts fragment after #', () => {
    expect(localName('https://example.org/ontology#PersonShape')).toBe('PersonShape')
  })

  it('extracts last path segment after /', () => {
    expect(localName('https://example.org/ontology/PersonShape')).toBe('PersonShape')
  })

  it('prefers # over / when both present', () => {
    expect(localName('https://example.org/ontology/ns#LocalName')).toBe('LocalName')
  })

  it('returns the full IRI when no separator', () => {
    expect(localName('urn:test')).toBe('urn:test')
  })

  it('handles empty fragment after #', () => {
    expect(localName('https://example.org/ontology#')).toBe('')
  })
})

describe('HSD vocabulary constants', () => {
  it('has correct namespace', () => {
    expect(HSD.NAMESPACE).toBe('https://hypersona.org/sdk/domain#')
  })

  it('builds class IRIs from namespace', () => {
    expect(HSD.SHAPE).toBe('https://hypersona.org/sdk/domain#Shape')
    expect(HSD.PROPERTY_CLASS).toBe('https://hypersona.org/sdk/domain#Property')
    expect(HSD.ENUMERATION).toBe('https://hypersona.org/sdk/domain#Enumeration')
  })

  it('builds property IRIs from namespace', () => {
    expect(HSD.TARGET_CLASS).toBe('https://hypersona.org/sdk/domain#targetClass')
    expect(HSD.EXTENDS).toBe('https://hypersona.org/sdk/domain#extends')
    expect(HSD.PATH).toBe('https://hypersona.org/sdk/domain#path')
    expect(HSD.DATATYPE).toBe('https://hypersona.org/sdk/domain#datatype')
  })
})

describe('XSD constants', () => {
  it('has correct XSD type IRIs', () => {
    expect(XSD.STRING).toBe('http://www.w3.org/2001/XMLSchema#string')
    expect(XSD.INTEGER).toBe('http://www.w3.org/2001/XMLSchema#integer')
    expect(XSD.BOOLEAN).toBe('http://www.w3.org/2001/XMLSchema#boolean')
    expect(XSD.DATE_TIME).toBe('http://www.w3.org/2001/XMLSchema#dateTime')
  })
})

describe('XSD_LABELS', () => {
  it('maps XSD IRIs to human-readable labels', () => {
    expect(XSD_LABELS[XSD.STRING]).toBe('string')
    expect(XSD_LABELS[XSD.INTEGER]).toBe('integer')
    expect(XSD_LABELS[XSD.BOOLEAN]).toBe('boolean')
    expect(XSD_LABELS[XSD.DATE_TIME]).toBe('dateTime')
  })
})

describe('standard RDF/RDFS constants', () => {
  it('has correct rdf:type', () => {
    expect(RDF_TYPE).toBe('http://www.w3.org/1999/02/22-rdf-syntax-ns#type')
  })

  it('has correct rdfs:label', () => {
    expect(RDFS_LABEL).toBe('http://www.w3.org/2000/01/rdf-schema#label')
  })
})
