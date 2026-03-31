<template>
  <div
    class="shape-node"
    :class="{ selected: selected }"
    @dblclick.stop="onDblClick"
  >
    <!-- Handles for Vue Flow connections -->
    <Handle type="target" :position="Position.Left" id="left-target" class="!bg-blue-500" />
    <Handle type="source" :position="Position.Right" id="right-source" class="!bg-blue-500" />
    <Handle type="target" :position="Position.Top" id="top-target" class="!bg-blue-500" />
    <Handle type="source" :position="Position.Bottom" id="bottom-source" class="!bg-blue-500" />

    <!-- Header -->
    <div class="node-header">
      <span class="node-type-pill">Shape</span>
      <span class="node-title">{{ shape.name }}</span>
    </div>

    <!-- Target class -->
    <div v-if="shape.targetClass" class="node-meta">
      <span class="meta-label">rdf:type</span>
      <span class="meta-value" :title="shape.targetClass">{{ localName(shape.targetClass) }}</span>
    </div>

    <!-- Extends badge -->
    <div v-if="shape.extendsShape" class="node-meta">
      <span class="meta-label">extends</span>
      <span class="meta-value">{{ shapeNameFor(shape.extendsShape) }}</span>
    </div>

    <!-- Properties table -->
    <div class="node-body">
      <div v-if="shape.properties.length === 0" class="no-props">
        No properties
      </div>
      <div
        v-for="prop in shape.properties"
        :key="prop.id"
        class="prop-row"
      >
        <span class="prop-name" :title="prop.pathIri">{{ prop.name }}</span>
        <span class="prop-type" :title="propTypeTitle(prop)">{{ propTypeLabel(prop) }}</span>
        <HBadge :variant="cardinalityBadgeVariant(prop)" class="prop-cardinality-badge">
          {{ cardinalityLabel(prop) }}
        </HBadge>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { Handle, Position } from '@vue-flow/core'
import type { NodeProps } from '@vue-flow/core'
import { HBadge } from '@thundr-be/hypersona-ui'
// HBadge is only used for cardinality badges in the prop rows (light background)
import { useOntologyStore } from '../store/ontology'
import type { HsdShape, HsdProperty } from '../model/types'
import { isMultiValued, isRequired, isLiteral, isNestedShape, isEnumeration, cardinalityLabel } from '../model/types'
import { localName, XSD_LABELS } from '../model/constants'

interface ShapeNodeData {
  shape: HsdShape
}

const props = defineProps<NodeProps<ShapeNodeData>>()
const emit = defineEmits<{ dblclick: [] }>()

const store = useOntologyStore()

const shape = computed(() => props.data.shape)
const selected = computed(() => store.selectedNodeId === shape.value.id)

function onDblClick() {
  store.selectNode(shape.value.id)
  emit('dblclick')
}

function shapeNameFor(iri: string): string {
  return store.shapes.get(iri)?.name ?? localName(iri)
}

function propTypeLabel(prop: HsdProperty): string {
  if (isLiteral(prop)) return XSD_LABELS[prop.datatype!] ?? localName(prop.datatype!)
  if (isNestedShape(prop)) {
    const name = store.shapes.get(prop.nodeShapeRef!)?.name ?? localName(prop.nodeShapeRef!)
    return `→ ${name}`
  }
  if (isEnumeration(prop)) {
    const name = store.enumerations.get(prop.enumerationRef!)?.name ?? localName(prop.enumerationRef!)
    return `enum: ${name}`
  }
  if (prop.uri) return 'URI'
  return '?'
}

function propTypeTitle(prop: HsdProperty): string {
  return prop.pathIri ?? prop.id
}

function cardinalityBadgeVariant(prop: HsdProperty): 'peach' | 'purple' | 'grey' {
  if (isMultiValued(prop)) return 'purple'
  if (isRequired(prop)) return 'peach'
  return 'grey'
}
</script>

<style scoped>
@reference "tailwindcss";
@reference "../style.css";

.shape-node {
  @apply bg-shape-bg border-2 border-shape-border rounded-lg shadow-md min-w-[220px] max-w-[320px] text-sm font-sans;
  transition: box-shadow 0.15s, border-color 0.15s;
}
.shape-node.selected {
  @apply border-shape-header shadow-lg ring-2 ring-shape-border;
}
.node-header {
  @apply bg-shape-header text-white px-3 py-1.5 rounded-t-md flex items-center gap-2;
}
.node-type-pill {
  font-size: 0.65rem;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  background: rgba(255, 255, 255, 0.2);
  border: 1px solid rgba(255, 255, 255, 0.4);
  color: #fff;
  padding: 1px 6px;
  border-radius: 4px;
  flex-shrink: 0;
}
.node-title {
  @apply font-semibold truncate;
}
.node-meta {
  @apply flex items-center gap-2 px-3 py-0.5 bg-blue-100 text-xs text-blue-800 border-b border-blue-200;
}
.meta-label {
  @apply font-mono text-blue-500 shrink-0;
}
.meta-value {
  @apply truncate;
}
.node-body {
  @apply divide-y divide-blue-100;
}
.no-props {
  @apply px-3 py-2 text-gray-400 italic text-xs;
}
.prop-row {
  @apply flex items-center gap-1.5 px-3 py-1 hover:bg-blue-100 transition-colors;
}
.prop-name {
  @apply font-medium text-gray-800 truncate flex-1;
}
.prop-type {
  @apply text-xs text-gray-500 font-mono truncate max-w-[80px];
}
.prop-cardinality-badge {
  @apply shrink-0;
}
</style>
