import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { HsdShape, HsdEnumeration, HsdProperty, HsdMember } from '../model/types'
import { parseTurtle } from '../io/turtleParser'
import { serializeTurtle } from '../io/turtleSerializer'
import { localName } from '../model/constants'

let _idCounter = 0
function newId(baseNamespace: string, kind: string): string {
  return `${baseNamespace}${kind}_${Date.now()}_${++_idCounter}`
}

export const useOntologyStore = defineStore('ontology', () => {
  const shapes = ref<Map<string, HsdShape>>(new Map())
  const enumerations = ref<Map<string, HsdEnumeration>>(new Map())
  const selectedNodeId = ref<string | null>(null)
  const baseNamespace = ref('https://example.org/ontology#')

  // ── Computed ─────────────────────────────────────────────────────────────

  const shapeList = computed(() => Array.from(shapes.value.values()))
  const enumerationList = computed(() => Array.from(enumerations.value.values()))

  const selectedShape = computed(() =>
    selectedNodeId.value ? shapes.value.get(selectedNodeId.value) ?? null : null
  )
  const selectedEnumeration = computed(() =>
    selectedNodeId.value ? enumerations.value.get(selectedNodeId.value) ?? null : null
  )

  // ── Shape CRUD ────────────────────────────────────────────────────────────

  function addShape(partial?: Partial<HsdShape>): HsdShape {
    const id = partial?.id ?? newId(baseNamespace.value, 'Shape')
    const shape: HsdShape = {
      id,
      name: partial?.name ?? localName(id),
      targetClass: partial?.targetClass,
      jsonLdContexts: partial?.jsonLdContexts ?? [],
      extendsShape: partial?.extendsShape,
      properties: partial?.properties ?? [],
    }
    shapes.value.set(id, shape)
    return shape
  }

  function updateShape(id: string, patch: Partial<Omit<HsdShape, 'id' | 'properties'>>): void {
    const shape = shapes.value.get(id)
    if (!shape) return
    Object.assign(shape, patch)
  }

  function removeShape(id: string): void {
    shapes.value.delete(id)
    // Clear references in other shapes
    shapes.value.forEach(s => {
      if (s.extendsShape === id) s.extendsShape = undefined
      s.properties.forEach(p => {
        if (p.nodeShapeRef === id) p.nodeShapeRef = undefined
      })
    })
    if (selectedNodeId.value === id) selectedNodeId.value = null
  }

  // ── Property CRUD ─────────────────────────────────────────────────────────

  function addProperty(shapeId: string, partial?: Partial<HsdProperty>): HsdProperty | null {
    const shape = shapes.value.get(shapeId)
    if (!shape) return null
    const id = partial?.id ?? newId(baseNamespace.value, `${localName(shapeId)}_prop`)
    const prop: HsdProperty = {
      id,
      name: partial?.name ?? localName(id),
      pathIri: partial?.pathIri,
      datatype: partial?.datatype,
      nodeShapeRef: partial?.nodeShapeRef,
      enumerationRef: partial?.enumerationRef,
      uri: partial?.uri ?? false,
      minCount: partial?.minCount,
      maxCount: partial?.maxCount,
    }
    shape.properties.push(prop)
    return prop
  }

  function updateProperty(shapeId: string, propId: string, patch: Partial<HsdProperty>): void {
    const shape = shapes.value.get(shapeId)
    if (!shape) return
    const idx = shape.properties.findIndex(p => p.id === propId)
    if (idx === -1) return
    Object.assign(shape.properties[idx], patch)
  }

  function removeProperty(shapeId: string, propId: string): void {
    const shape = shapes.value.get(shapeId)
    if (!shape) return
    shape.properties = shape.properties.filter(p => p.id !== propId)
  }

  function moveProperty(shapeId: string, propId: string, direction: 'up' | 'down'): void {
    const shape = shapes.value.get(shapeId)
    if (!shape) return
    const idx = shape.properties.findIndex(p => p.id === propId)
    if (idx === -1) return
    const newIdx = direction === 'up' ? idx - 1 : idx + 1
    if (newIdx < 0 || newIdx >= shape.properties.length) return
    const props = [...shape.properties]
    ;[props[idx], props[newIdx]] = [props[newIdx], props[idx]]
    shape.properties = props
  }

  // ── Enumeration CRUD ──────────────────────────────────────────────────────

  function addEnumeration(partial?: Partial<HsdEnumeration>): HsdEnumeration {
    const id = partial?.id ?? newId(baseNamespace.value, 'Enum')
    const enumeration: HsdEnumeration = {
      id,
      name: partial?.name ?? localName(id),
      members: partial?.members ?? [],
    }
    enumerations.value.set(id, enumeration)
    return enumeration
  }

  function updateEnumeration(id: string, patch: Partial<Omit<HsdEnumeration, 'id' | 'members'>>): void {
    const enumeration = enumerations.value.get(id)
    if (!enumeration) return
    Object.assign(enumeration, patch)
  }

  function removeEnumeration(id: string): void {
    enumerations.value.delete(id)
    // Clear references in shapes
    shapes.value.forEach(s => {
      s.properties.forEach(p => {
        if (p.enumerationRef === id) p.enumerationRef = undefined
      })
    })
    if (selectedNodeId.value === id) selectedNodeId.value = null
  }

  // ── Member CRUD ───────────────────────────────────────────────────────────

  function addMember(enumId: string, partial?: Partial<HsdMember>): HsdMember | null {
    const enumeration = enumerations.value.get(enumId)
    if (!enumeration) return null
    const id = partial?.id ?? newId(baseNamespace.value, `${localName(enumId)}_member`)
    const member: HsdMember = {
      id,
      name: partial?.name ?? localName(id),
    }
    enumeration.members.push(member)
    return member
  }

  function updateMember(enumId: string, memberId: string, patch: Partial<HsdMember>): void {
    const enumeration = enumerations.value.get(enumId)
    if (!enumeration) return
    const member = enumeration.members.find(m => m.id === memberId)
    if (!member) return
    Object.assign(member, patch)
  }

  function removeMember(enumId: string, memberId: string): void {
    const enumeration = enumerations.value.get(enumId)
    if (!enumeration) return
    enumeration.members = enumeration.members.filter(m => m.id !== memberId)
  }

  // ── Selection ─────────────────────────────────────────────────────────────

  function selectNode(id: string | null): void {
    selectedNodeId.value = id
  }

  // ── Import / Export ───────────────────────────────────────────────────────

  async function importFromTurtle(text: string): Promise<void> {
    const { parsedShapes, parsedEnumerations, detectedNamespace } = await parseTurtle(text)
    shapes.value.clear()
    enumerations.value.clear()
    selectedNodeId.value = null
    if (detectedNamespace) baseNamespace.value = detectedNamespace
    parsedShapes.forEach(s => shapes.value.set(s.id, s))
    parsedEnumerations.forEach(e => enumerations.value.set(e.id, e))
  }

  function exportToTurtle(): string {
    return serializeTurtle(
      Array.from(shapes.value.values()),
      Array.from(enumerations.value.values()),
      baseNamespace.value,
    )
  }

  function clear(): void {
    shapes.value.clear()
    enumerations.value.clear()
    selectedNodeId.value = null
  }

  return {
    shapes,
    enumerations,
    selectedNodeId,
    baseNamespace,
    shapeList,
    enumerationList,
    selectedShape,
    selectedEnumeration,
    addShape,
    updateShape,
    removeShape,
    addProperty,
    updateProperty,
    removeProperty,
    moveProperty,
    addEnumeration,
    updateEnumeration,
    removeEnumeration,
    addMember,
    updateMember,
    removeMember,
    selectNode,
    importFromTurtle,
    exportToTurtle,
    clear,
  }
})
