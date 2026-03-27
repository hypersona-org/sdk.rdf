import { describe, it, expect, beforeEach } from 'vitest'
import { setActivePinia, createPinia } from 'pinia'
import { useOntologyStore } from '../ontology'
import { XSD } from '../../model/constants'

beforeEach(() => {
  setActivePinia(createPinia())
})

describe('useOntologyStore', () => {
  // ── Shapes ──────────────────────────────────────────────────────────────

  describe('shape CRUD', () => {
    it('adds a shape with generated ID', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Person' })
      expect(shape.id).toContain('example.org')
      expect(shape.name).toBe('Person')
      expect(store.shapeList).toHaveLength(1)
    })

    it('adds a shape with explicit ID', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ id: 'urn:test:Shape1', name: 'Explicit' })
      expect(shape.id).toBe('urn:test:Shape1')
    })

    it('updates shape fields', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Old' })
      store.updateShape(shape.id, { name: 'New', targetClass: 'urn:type:New' })
      expect(store.shapes.get(shape.id)!.name).toBe('New')
      expect(store.shapes.get(shape.id)!.targetClass).toBe('urn:type:New')
    })

    it('removes a shape', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'ToDelete' })
      store.removeShape(shape.id)
      expect(store.shapeList).toHaveLength(0)
    })

    it('clears extendsShape references when removing a parent shape', () => {
      const store = useOntologyStore()
      const parent = store.addShape({ name: 'Parent' })
      const child = store.addShape({ name: 'Child', extendsShape: parent.id })
      store.removeShape(parent.id)
      expect(store.shapes.get(child.id)!.extendsShape).toBeUndefined()
    })

    it('clears nodeShapeRef references when removing a referenced shape', () => {
      const store = useOntologyStore()
      const target = store.addShape({ name: 'Address' })
      const source = store.addShape({ name: 'Person' })
      store.addProperty(source.id, { name: 'address', nodeShapeRef: target.id })
      store.removeShape(target.id)
      const prop = store.shapes.get(source.id)!.properties[0]
      expect(prop.nodeShapeRef).toBeUndefined()
    })
  })

  // ── Properties ──────────────────────────────────────────────────────────

  describe('property CRUD', () => {
    it('adds a property to a shape', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      const prop = store.addProperty(shape.id, { name: 'field', datatype: XSD.STRING })
      expect(prop).not.toBeNull()
      expect(store.shapes.get(shape.id)!.properties).toHaveLength(1)
    })

    it('returns null for non-existent shape', () => {
      const store = useOntologyStore()
      const prop = store.addProperty('nonexistent', { name: 'x' })
      expect(prop).toBeNull()
    })

    it('updates a property', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      const prop = store.addProperty(shape.id, { name: 'old' })!
      store.updateProperty(shape.id, prop.id, { name: 'new', minCount: 1 })
      const updated = store.shapes.get(shape.id)!.properties[0]
      expect(updated.name).toBe('new')
      expect(updated.minCount).toBe(1)
    })

    it('removes a property', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      const prop = store.addProperty(shape.id, { name: 'toRemove' })!
      store.removeProperty(shape.id, prop.id)
      expect(store.shapes.get(shape.id)!.properties).toHaveLength(0)
    })

    it('moves a property up', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      store.addProperty(shape.id, { name: 'first' })!
      const p2 = store.addProperty(shape.id, { name: 'second' })!
      store.moveProperty(shape.id, p2.id, 'up')
      const names = store.shapes.get(shape.id)!.properties.map(p => p.name)
      expect(names).toEqual(['second', 'first'])
    })

    it('moves a property down', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      const p1 = store.addProperty(shape.id, { name: 'first' })!
      store.addProperty(shape.id, { name: 'second' })!
      store.moveProperty(shape.id, p1.id, 'down')
      const names = store.shapes.get(shape.id)!.properties.map(p => p.name)
      expect(names).toEqual(['second', 'first'])
    })

    it('does not move past boundaries', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      const p1 = store.addProperty(shape.id, { name: 'only' })!
      store.moveProperty(shape.id, p1.id, 'up')
      expect(store.shapes.get(shape.id)!.properties[0].name).toBe('only')
    })
  })

  // ── Enumerations ────────────────────────────────────────────────────────

  describe('enumeration CRUD', () => {
    it('adds an enumeration', () => {
      const store = useOntologyStore()
      const e = store.addEnumeration({ name: 'Color' })
      expect(e.name).toBe('Color')
      expect(store.enumerationList).toHaveLength(1)
    })

    it('updates an enumeration', () => {
      const store = useOntologyStore()
      const e = store.addEnumeration({ name: 'Old' })
      store.updateEnumeration(e.id, { name: 'New' })
      expect(store.enumerations.get(e.id)!.name).toBe('New')
    })

    it('removes an enumeration and clears property references', () => {
      const store = useOntologyStore()
      const e = store.addEnumeration({ name: 'Status' })
      const shape = store.addShape({ name: 'Test' })
      store.addProperty(shape.id, { name: 'status', enumerationRef: e.id })
      store.removeEnumeration(e.id)
      expect(store.enumerationList).toHaveLength(0)
      expect(store.shapes.get(shape.id)!.properties[0].enumerationRef).toBeUndefined()
    })
  })

  // ── Members ─────────────────────────────────────────────────────────────

  describe('member CRUD', () => {
    it('adds a member to an enumeration', () => {
      const store = useOntologyStore()
      const e = store.addEnumeration({ name: 'Color' })
      const m = store.addMember(e.id, { name: 'red' })
      expect(m).not.toBeNull()
      expect(store.enumerations.get(e.id)!.members).toHaveLength(1)
    })

    it('updates a member name', () => {
      const store = useOntologyStore()
      const e = store.addEnumeration({ name: 'Color' })
      const m = store.addMember(e.id, { name: 'red' })!
      store.updateMember(e.id, m.id, { name: 'crimson' })
      expect(store.enumerations.get(e.id)!.members[0].name).toBe('crimson')
    })

    it('removes a member', () => {
      const store = useOntologyStore()
      const e = store.addEnumeration({ name: 'Color' })
      const m = store.addMember(e.id, { name: 'red' })!
      store.removeMember(e.id, m.id)
      expect(store.enumerations.get(e.id)!.members).toHaveLength(0)
    })
  })

  // ── Selection ───────────────────────────────────────────────────────────

  describe('selection', () => {
    it('selects a shape', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      store.selectNode(shape.id)
      expect(store.selectedNodeId).toBe(shape.id)
      expect(store.selectedShape).toBeTruthy()
      expect(store.selectedEnumeration).toBeNull()
    })

    it('selects an enumeration', () => {
      const store = useOntologyStore()
      const e = store.addEnumeration({ name: 'Status' })
      store.selectNode(e.id)
      expect(store.selectedEnumeration).toBeTruthy()
      expect(store.selectedShape).toBeNull()
    })

    it('deselects on null', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      store.selectNode(shape.id)
      store.selectNode(null)
      expect(store.selectedNodeId).toBeNull()
    })

    it('clears selection when selected node is deleted', () => {
      const store = useOntologyStore()
      const shape = store.addShape({ name: 'Test' })
      store.selectNode(shape.id)
      store.removeShape(shape.id)
      expect(store.selectedNodeId).toBeNull()
    })
  })

  // ── Import / Export ────────────────────────────────────────────────────

  describe('importFromTurtle', () => {
    it('populates shapes and enumerations from Turtle', async () => {
      const store = useOntologyStore()
      await store.importFromTurtle(`
        @prefix hsd:  <https://hypersona.org/sdk/domain#> .
        @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
        @prefix ex:   <https://example.org/> .

        ex:FooShape a hsd:Shape ; rdfs:label "Foo" .
        ex:BarEnum a hsd:Enumeration ; rdfs:label "Bar" .
      `)
      expect(store.shapeList).toHaveLength(1)
      expect(store.enumerationList).toHaveLength(1)
    })

    it('clears previous data on import', async () => {
      const store = useOntologyStore()
      store.addShape({ name: 'Old' })
      await store.importFromTurtle(`
        @prefix hsd:  <https://hypersona.org/sdk/domain#> .
        @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
        @prefix ex:   <https://example.org/> .

        ex:NewShape a hsd:Shape ; rdfs:label "New" .
      `)
      expect(store.shapeList).toHaveLength(1)
      expect(store.shapeList[0].name).toBe('New')
    })
  })

  describe('exportToTurtle', () => {
    it('produces valid Turtle from current state', () => {
      const store = useOntologyStore()
      store.addShape({ name: 'TestShape' })
      const turtle = store.exportToTurtle()
      expect(turtle).toContain('hsd:Shape')
      expect(turtle).toContain('"TestShape"')
    })
  })

  describe('clear', () => {
    it('removes all shapes and enumerations', () => {
      const store = useOntologyStore()
      store.addShape({ name: 'A' })
      store.addEnumeration({ name: 'B' })
      store.clear()
      expect(store.shapeList).toHaveLength(0)
      expect(store.enumerationList).toHaveLength(0)
    })
  })
})
