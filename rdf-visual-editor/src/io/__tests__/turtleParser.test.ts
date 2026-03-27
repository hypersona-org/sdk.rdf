import { describe, it, expect } from 'vitest'
import { parseTurtle } from '../turtleParser'
import { XSD } from '../../model/constants'

const SAMPLE_ONTOLOGY = `
@prefix hsd:  <https://hypersona.org/sdk/domain#> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
@prefix ex:   <https://example.org/ontology#> .

ex:StatusEnum
    a hsd:Enumeration ;
    rdfs:label "Status" ;
    hsd:member ex:Active, ex:Inactive, ex:Pending .

ex:Active   rdfs:label "active" .
ex:Inactive rdfs:label "inactive" .
ex:Pending  rdfs:label "pending" .

ex:PersonShape
    a hsd:Shape ;
    rdfs:label "Person" ;
    hsd:targetClass ex:Person ;
    hsd:jsonLdContext <https://example.org/contexts/person.jsonld> ;
    hsd:property ex:PersonShape_name, ex:PersonShape_age, ex:PersonShape_email,
                 ex:PersonShape_address, ex:PersonShape_status, ex:PersonShape_employer .

ex:PersonShape_name
    a hsd:Property ;
    rdfs:label "name" ;
    hsd:path ex:name ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .

ex:PersonShape_age
    a hsd:Property ;
    rdfs:label "age" ;
    hsd:path ex:age ;
    hsd:datatype xsd:integer ;
    hsd:minCount 0 ;
    hsd:maxCount 1 .

ex:PersonShape_email
    a hsd:Property ;
    rdfs:label "emails" ;
    hsd:path ex:email ;
    hsd:datatype xsd:string ;
    hsd:maxCount -1 .

ex:PersonShape_address
    a hsd:Property ;
    rdfs:label "address" ;
    hsd:path ex:address ;
    hsd:nodeShape ex:AddressShape ;
    hsd:minCount 0 ;
    hsd:maxCount 1 .

ex:PersonShape_status
    a hsd:Property ;
    rdfs:label "status" ;
    hsd:path ex:status ;
    hsd:enumeration ex:StatusEnum ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .

ex:PersonShape_employer
    a hsd:Property ;
    rdfs:label "employer" ;
    hsd:path ex:employer ;
    hsd:uri true ;
    hsd:minCount 0 ;
    hsd:maxCount 1 .

ex:AddressShape
    a hsd:Shape ;
    rdfs:label "Address" ;
    hsd:targetClass ex:Address ;
    hsd:property ex:AddressShape_street, ex:AddressShape_city .

ex:AddressShape_street
    a hsd:Property ;
    rdfs:label "street" ;
    hsd:path ex:street ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .

ex:AddressShape_city
    a hsd:Property ;
    rdfs:label "city" ;
    hsd:path ex:city ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .
`

describe('parseTurtle', () => {
  it('extracts the correct number of shapes', async () => {
    const result = await parseTurtle(SAMPLE_ONTOLOGY)
    expect(result.parsedShapes).toHaveLength(2)
  })

  it('extracts the correct number of enumerations', async () => {
    const result = await parseTurtle(SAMPLE_ONTOLOGY)
    expect(result.parsedEnumerations).toHaveLength(1)
  })

  it('detects the primary namespace', async () => {
    const result = await parseTurtle(SAMPLE_ONTOLOGY)
    expect(result.detectedNamespace).toBe('https://example.org/ontology#')
  })

  describe('shapes', () => {
    it('parses PersonShape correctly', async () => {
      const { parsedShapes } = await parseTurtle(SAMPLE_ONTOLOGY)
      const person = parsedShapes.find(s => s.name === 'Person')
      expect(person).toBeDefined()
      expect(person!.id).toBe('https://example.org/ontology#PersonShape')
      expect(person!.targetClass).toBe('https://example.org/ontology#Person')
      expect(person!.jsonLdContexts).toEqual(['https://example.org/contexts/person.jsonld'])
      expect(person!.properties).toHaveLength(6)
    })

    it('parses AddressShape correctly', async () => {
      const { parsedShapes } = await parseTurtle(SAMPLE_ONTOLOGY)
      const address = parsedShapes.find(s => s.name === 'Address')
      expect(address).toBeDefined()
      expect(address!.targetClass).toBe('https://example.org/ontology#Address')
      expect(address!.properties).toHaveLength(2)
    })
  })

  describe('properties', () => {
    it('parses a required literal property', async () => {
      const { parsedShapes } = await parseTurtle(SAMPLE_ONTOLOGY)
      const person = parsedShapes.find(s => s.name === 'Person')!
      const nameProp = person.properties.find(p => p.name === 'name')
      expect(nameProp).toBeDefined()
      expect(nameProp!.datatype).toBe(XSD.STRING)
      expect(nameProp!.minCount).toBe(1)
      expect(nameProp!.maxCount).toBe(1)
      expect(nameProp!.pathIri).toBe('https://example.org/ontology#name')
    })

    it('parses an optional integer property', async () => {
      const { parsedShapes } = await parseTurtle(SAMPLE_ONTOLOGY)
      const person = parsedShapes.find(s => s.name === 'Person')!
      const ageProp = person.properties.find(p => p.name === 'age')
      expect(ageProp).toBeDefined()
      expect(ageProp!.datatype).toBe(XSD.INTEGER)
      expect(ageProp!.minCount).toBe(0)
      expect(ageProp!.maxCount).toBe(1)
    })

    it('parses a multi-valued property', async () => {
      const { parsedShapes } = await parseTurtle(SAMPLE_ONTOLOGY)
      const person = parsedShapes.find(s => s.name === 'Person')!
      const emailProp = person.properties.find(p => p.name === 'emails')
      expect(emailProp).toBeDefined()
      expect(emailProp!.maxCount).toBe(-1)
    })

    it('parses a nested shape reference', async () => {
      const { parsedShapes } = await parseTurtle(SAMPLE_ONTOLOGY)
      const person = parsedShapes.find(s => s.name === 'Person')!
      const addressProp = person.properties.find(p => p.name === 'address')
      expect(addressProp).toBeDefined()
      expect(addressProp!.nodeShapeRef).toBe('https://example.org/ontology#AddressShape')
    })

    it('parses an enumeration reference', async () => {
      const { parsedShapes } = await parseTurtle(SAMPLE_ONTOLOGY)
      const person = parsedShapes.find(s => s.name === 'Person')!
      const statusProp = person.properties.find(p => p.name === 'status')
      expect(statusProp).toBeDefined()
      expect(statusProp!.enumerationRef).toBe('https://example.org/ontology#StatusEnum')
    })

    it('parses a URI reference property', async () => {
      const { parsedShapes } = await parseTurtle(SAMPLE_ONTOLOGY)
      const person = parsedShapes.find(s => s.name === 'Person')!
      const employerProp = person.properties.find(p => p.name === 'employer')
      expect(employerProp).toBeDefined()
      expect(employerProp!.uri).toBe(true)
    })
  })

  describe('enumerations', () => {
    it('parses StatusEnum with members', async () => {
      const { parsedEnumerations } = await parseTurtle(SAMPLE_ONTOLOGY)
      const status = parsedEnumerations.find(e => e.name === 'Status')
      expect(status).toBeDefined()
      expect(status!.id).toBe('https://example.org/ontology#StatusEnum')
      expect(status!.members).toHaveLength(3)
      const memberNames = status!.members.map(m => m.name).sort()
      expect(memberNames).toEqual(['active', 'inactive', 'pending'])
    })
  })

  describe('edge cases', () => {
    it('handles empty Turtle', async () => {
      const result = await parseTurtle('')
      expect(result.parsedShapes).toHaveLength(0)
      expect(result.parsedEnumerations).toHaveLength(0)
      expect(result.detectedNamespace).toBeNull()
    })

    it('handles Turtle with no HSD types', async () => {
      const turtle = `
        @prefix ex: <https://example.org/> .
        ex:Foo ex:bar "baz" .
      `
      const result = await parseTurtle(turtle)
      expect(result.parsedShapes).toHaveLength(0)
      expect(result.parsedEnumerations).toHaveLength(0)
    })
  })
})
