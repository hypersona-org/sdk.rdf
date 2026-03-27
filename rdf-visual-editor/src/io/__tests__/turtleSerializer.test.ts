import { describe, it, expect } from 'vitest'
import { serializeTurtle } from '../turtleSerializer'
import { parseTurtle } from '../turtleParser'
import type { HsdShape, HsdEnumeration } from '../../model/types'
import { XSD } from '../../model/constants'

const BASE_NS = 'https://example.org/ontology#'

function makeShape(overrides: Partial<HsdShape> = {}): HsdShape {
  return {
    id: BASE_NS + 'TestShape',
    name: 'Test',
    jsonLdContexts: [],
    properties: [],
    ...overrides,
  }
}

function makeEnum(overrides: Partial<HsdEnumeration> = {}): HsdEnumeration {
  return {
    id: BASE_NS + 'TestEnum',
    name: 'TestEnum',
    members: [],
    ...overrides,
  }
}

describe('serializeTurtle', () => {
  it('serializes an empty model to valid Turtle with prefixes', () => {
    const result = serializeTurtle([], [], BASE_NS)
    expect(result).toContain('@prefix')
  })

  it('serializes a shape with basic fields', () => {
    const shape = makeShape({
      targetClass: BASE_NS + 'Test',
    })
    const result = serializeTurtle([shape], [], BASE_NS)
    expect(result).toContain('hsd:Shape')
    expect(result).toContain('"Test"')
    expect(result).toContain('hsd:targetClass')
  })

  it('serializes shape properties', () => {
    const shape = makeShape({
      properties: [
        {
          id: BASE_NS + 'TestShape_name',
          name: 'name',
          pathIri: BASE_NS + 'name',
          datatype: XSD.STRING,
          uri: false,
          minCount: 1,
          maxCount: 1,
        },
      ],
    })
    const result = serializeTurtle([shape], [], BASE_NS)
    expect(result).toContain('hsd:Property')
    expect(result).toContain('"name"')
    expect(result).toContain('hsd:path')
    expect(result).toContain('hsd:datatype')
    expect(result).toContain('hsd:minCount')
    expect(result).toContain('hsd:maxCount')
  })

  it('serializes enumerations with members', () => {
    const enumeration = makeEnum({
      members: [
        { id: BASE_NS + 'Foo', name: 'foo' },
        { id: BASE_NS + 'Bar', name: 'bar' },
      ],
    })
    const result = serializeTurtle([], [enumeration], BASE_NS)
    expect(result).toContain('hsd:Enumeration')
    expect(result).toContain('"TestEnum"')
    expect(result).toContain('hsd:member')
    expect(result).toContain('"foo"')
    expect(result).toContain('"bar"')
  })

  it('serializes URI reference properties', () => {
    const shape = makeShape({
      properties: [{
        id: BASE_NS + 'TestShape_ref',
        name: 'ref',
        pathIri: BASE_NS + 'ref',
        uri: true,
        minCount: 0,
        maxCount: 1,
      }],
    })
    const result = serializeTurtle([shape], [], BASE_NS)
    expect(result).toContain('hsd:uri')
    expect(result).toContain('"true"')
  })

  it('serializes extends relationship', () => {
    const parent = makeShape({ id: BASE_NS + 'ParentShape', name: 'Parent' })
    const child = makeShape({
      id: BASE_NS + 'ChildShape',
      name: 'Child',
      extendsShape: BASE_NS + 'ParentShape',
    })
    const result = serializeTurtle([parent, child], [], BASE_NS)
    expect(result).toContain('hsd:extends')
  })

  it('serializes jsonLdContext URIs', () => {
    const shape = makeShape({
      jsonLdContexts: ['https://example.org/ctx1.jsonld', 'https://example.org/ctx2.jsonld'],
    })
    const result = serializeTurtle([shape], [], BASE_NS)
    expect(result).toContain('hsd:jsonLdContext')
    expect(result).toContain('ctx1')
    expect(result).toContain('ctx2')
  })
})

describe('round-trip: parse → serialize → parse', () => {
  const ROUND_TRIP_TTL = `
@prefix hsd:  <https://hypersona.org/sdk/domain#> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
@prefix ex:   <https://example.org/ontology#> .

ex:ColorEnum
    a hsd:Enumeration ;
    rdfs:label "Color" ;
    hsd:member ex:Red, ex:Blue .

ex:Red  rdfs:label "red" .
ex:Blue rdfs:label "blue" .

ex:WidgetShape
    a hsd:Shape ;
    rdfs:label "Widget" ;
    hsd:targetClass ex:Widget ;
    hsd:property ex:WidgetShape_label, ex:WidgetShape_color .

ex:WidgetShape_label
    a hsd:Property ;
    rdfs:label "label" ;
    hsd:path ex:label ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .

ex:WidgetShape_color
    a hsd:Property ;
    rdfs:label "color" ;
    hsd:path ex:color ;
    hsd:enumeration ex:ColorEnum ;
    hsd:minCount 0 ;
    hsd:maxCount 1 .
`

  it('preserves shapes through round-trip', async () => {
    // Parse original
    const first = await parseTurtle(ROUND_TRIP_TTL)

    // Serialize
    const turtle = serializeTurtle(
      first.parsedShapes,
      first.parsedEnumerations,
      first.detectedNamespace ?? BASE_NS,
    )

    // Parse serialized output
    const second = await parseTurtle(turtle)

    // Compare
    expect(second.parsedShapes).toHaveLength(first.parsedShapes.length)
    expect(second.parsedEnumerations).toHaveLength(first.parsedEnumerations.length)

    const widgetFirst = first.parsedShapes.find(s => s.name === 'Widget')!
    const widgetSecond = second.parsedShapes.find(s => s.name === 'Widget')!
    expect(widgetSecond.targetClass).toBe(widgetFirst.targetClass)
    expect(widgetSecond.properties).toHaveLength(widgetFirst.properties.length)
  })

  it('preserves enumerations through round-trip', async () => {
    const first = await parseTurtle(ROUND_TRIP_TTL)
    const turtle = serializeTurtle(
      first.parsedShapes,
      first.parsedEnumerations,
      first.detectedNamespace ?? BASE_NS,
    )
    const second = await parseTurtle(turtle)

    const colorFirst = first.parsedEnumerations.find(e => e.name === 'Color')!
    const colorSecond = second.parsedEnumerations.find(e => e.name === 'Color')!
    expect(colorSecond.members).toHaveLength(colorFirst.members.length)
    const firstNames = colorFirst.members.map(m => m.name).sort()
    const secondNames = colorSecond.members.map(m => m.name).sort()
    expect(secondNames).toEqual(firstNames)
  })

  it('preserves property cardinality through round-trip', async () => {
    const first = await parseTurtle(ROUND_TRIP_TTL)
    const turtle = serializeTurtle(
      first.parsedShapes,
      first.parsedEnumerations,
      first.detectedNamespace ?? BASE_NS,
    )
    const second = await parseTurtle(turtle)

    const widget = second.parsedShapes.find(s => s.name === 'Widget')!
    const labelProp = widget.properties.find(p => p.name === 'label')!
    expect(labelProp.minCount).toBe(1)
    expect(labelProp.maxCount).toBe(1)
    expect(labelProp.datatype).toBe(XSD.STRING)
  })
})
