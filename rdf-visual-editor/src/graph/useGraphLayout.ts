/**
 * Derives Vue Flow nodes and edges from the Pinia ontology store.
 * Node positions are stored separately and persist across re-renders.
 */
import { computed, reactive } from 'vue'
import { MarkerType } from '@vue-flow/core'
import type { Node, Edge } from '@vue-flow/core'
import { useOntologyStore } from '../store/ontology'
import type { HsdShape } from '../model/types'

/** Stored positions for nodes (keyed by IRI). Not serialized to Turtle. */
const nodePositions = reactive<Map<string, { x: number; y: number }>>(new Map())

let _layoutGeneration = 0

/** Auto-layout: simple grid positioning for newly seen nodes. */
function getOrCreatePosition(id: string, index: number): { x: number; y: number } {
  if (nodePositions.has(id)) return nodePositions.get(id)!
  const col = index % 3
  const row = Math.floor(index / 3)
  const pos = { x: col * 380 + 60, y: row * 280 + 60 }
  nodePositions.set(id, pos)
  return pos
}

export function useGraphLayout() {
  const store = useOntologyStore()

  // ── Nodes ──────────────────────────────────────────────────────────────────

  const nodes = computed<Node[]>(() => {
    _layoutGeneration++ // track reactivity
    const result: Node[] = []
    let idx = 0

    for (const shape of store.shapeList) {
      const pos = getOrCreatePosition(shape.id, idx++)
      result.push({
        id: shape.id,
        type: 'shape',
        position: pos,
        data: { shape },
        // Avoid label (rendered inside custom node)
        label: undefined,
      })
    }

    for (const enumeration of store.enumerationList) {
      const pos = getOrCreatePosition(enumeration.id, idx++)
      result.push({
        id: enumeration.id,
        type: 'enumeration',
        position: pos,
        data: { enumeration },
        label: undefined,
      })
    }

    return result
  })

  // ── Edges ──────────────────────────────────────────────────────────────────

  const edges = computed<Edge[]>(() => {
    const result: Edge[] = []

    for (const shape of store.shapeList) {
      // Shape inheritance
      if (shape.extendsShape && store.shapes.has(shape.extendsShape)) {
        result.push(makeExtendsEdge(shape))
      }

      // Property references
      for (const prop of shape.properties) {
        if (prop.nodeShapeRef && store.shapes.has(prop.nodeShapeRef)) {
          result.push(makeNodeShapeEdge(shape, prop.nodeShapeRef, prop.name, prop.id))
        }
        if (prop.enumerationRef && store.enumerations.has(prop.enumerationRef)) {
          result.push(makeEnumRefEdge(shape, prop.enumerationRef, prop.name, prop.id))
        }
      }
    }

    return result
  })

  // ── Node position update (called by Vue Flow on drag) ─────────────────────

  function onNodeDragStop({ node }: { node: { id: string; position: { x: number; y: number } } }) {
    nodePositions.set(node.id, node.position)
  }

  /** Clear all stored positions (useful on import). */
  function resetPositions() {
    nodePositions.clear()
  }

  return {
    nodes,
    edges,
    /** Pass this directly to @node-drag-stop on VueFlow. */
    onNodeDragStop,
    resetPositions,
    nodePositions,
  }
}

// ── Edge factory helpers ───────────────────────────────────────────────────────

function makeExtendsEdge(shape: HsdShape): Edge {
  return {
    id: `extends-${shape.id}`,
    source: shape.id,
    target: shape.extendsShape!,
    sourceHandle: 'right-source',
    targetHandle: 'left-target',
    type: 'smoothstep',
    animated: false,
    label: 'extends',
    style: { stroke: '#6366f1', strokeDasharray: '6 3' },
    labelStyle: { fill: '#6366f1', fontSize: '11px', fontWeight: 600 },
    markerEnd: { type: MarkerType.ArrowClosed, color: '#6366f1' },
  }
}

function makeNodeShapeEdge(
  source: HsdShape,
  targetId: string,
  propName: string,
  propId: string,
): Edge {
  return {
    id: `nodeShape-${propId}`,
    source: source.id,
    target: targetId,
    sourceHandle: 'right-source',
    targetHandle: 'left-target',
    type: 'smoothstep',
    animated: false,
    label: propName,
    style: { stroke: '#3b82f6' },
    labelStyle: { fill: '#1d4ed8', fontSize: '11px' },
    markerEnd: { type: MarkerType.ArrowClosed, color: '#3b82f6' },
  }
}

function makeEnumRefEdge(
  source: HsdShape,
  targetId: string,
  propName: string,
  propId: string,
): Edge {
  return {
    id: `enumRef-${propId}`,
    source: source.id,
    target: targetId,
    sourceHandle: 'bottom-source',
    targetHandle: 'top-target',
    type: 'smoothstep',
    animated: false,
    label: propName,
    style: { stroke: '#10b981', strokeDasharray: '4 2' },
    labelStyle: { fill: '#065f46', fontSize: '11px' },
    markerEnd: { type: MarkerType.ArrowClosed, color: '#10b981' },
  }
}
