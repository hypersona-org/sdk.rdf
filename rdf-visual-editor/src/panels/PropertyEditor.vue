<template>
  <div class="prop-editor">
    <!-- Row summary (collapsed) -->
    <div class="prop-summary" @click="toggleExpand">
      <span class="prop-name-text">{{ prop.name || '(unnamed)' }}</span>
      <span class="prop-type-text">{{ typeLabel }}</span>
      <span class="prop-card-text" :class="cardClass">{{ cardLabel }}</span>
      <div class="prop-actions">
        <button @click.stop="emit('moveUp')" title="Move up" class="icon-btn">&#x25B2;</button>
        <button @click.stop="emit('moveDown')" title="Move down" class="icon-btn">&#x25BC;</button>
        <button @click.stop="emit('remove')" title="Delete" class="icon-btn text-red-500">&#x2715;</button>
        <span class="expand-icon">{{ expanded ? '&#x25B4;' : '&#x25BE;' }}</span>
      </div>
    </div>

    <!-- Expanded form -->
    <div v-if="expanded" class="prop-form">
      <div class="form-row">
        <label class="form-label">Name</label>
        <input v-model="local.name" class="form-input" placeholder="propertyName" @change="save" />
      </div>
      <div class="form-row">
        <label class="form-label">Path IRI</label>
        <input v-model="local.pathIri" class="form-input font-mono text-xs" placeholder="https://example.org/predicate" @change="save" />
      </div>

      <!-- Type selector -->
      <div class="form-row">
        <label class="form-label">Type</label>
        <select v-model="typeMode" class="form-select" @change="onTypeModeChange">
          <option value="literal">Literal (XSD)</option>
          <option value="shape">Shape reference</option>
          <option value="enum">Enumeration</option>
          <option value="uri">External URI</option>
        </select>
      </div>

      <!-- Literal: XSD type -->
      <div v-if="typeMode === 'literal'" class="form-row">
        <label class="form-label">XSD type</label>
        <select v-model="local.datatype" class="form-select" @change="save">
          <option v-for="(label, iri) in XSD_LABELS" :key="iri" :value="iri">{{ label }}</option>
        </select>
      </div>

      <!-- Shape ref -->
      <div v-if="typeMode === 'shape'" class="form-row">
        <label class="form-label">Shape</label>
        <select v-model="local.nodeShapeRef" class="form-select" @change="save">
          <option value="">-- select --</option>
          <option v-for="s in otherShapes" :key="s.id" :value="s.id">{{ s.name }}</option>
        </select>
      </div>

      <!-- Enum ref -->
      <div v-if="typeMode === 'enum'" class="form-row">
        <label class="form-label">Enumeration</label>
        <select v-model="local.enumerationRef" class="form-select" @change="save">
          <option value="">-- select --</option>
          <option v-for="e in enumerations" :key="e.id" :value="e.id">{{ e.name }}</option>
        </select>
      </div>

      <!-- Cardinality -->
      <div class="form-row">
        <label class="form-label">Min count</label>
        <input
          type="number"
          v-model.number="local.minCount"
          class="form-input w-20"
          min="0"
          placeholder="0"
          @change="save"
        />
      </div>
      <div class="form-row">
        <label class="form-label">Max count</label>
        <input
          type="number"
          v-model.number="local.maxCount"
          class="form-input w-20"
          placeholder="-1 (unbounded)"
          @change="save"
        />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, reactive, watch } from 'vue'
import { useOntologyStore } from '../store/ontology'
import type { HsdProperty } from '../model/types'
import { isLiteral, isNestedShape, isEnumeration, cardinalityLabel } from '../model/types'
import { XSD, XSD_LABELS } from '../model/constants'

const props = defineProps<{ shapeId: string; prop: HsdProperty }>()
const emit = defineEmits<{ remove: []; moveUp: []; moveDown: [] }>()

const store = useOntologyStore()
const expanded = ref(false)

/** Local editable copy */
const local = reactive<HsdProperty>({ ...props.prop })

watch(() => props.prop, (p) => Object.assign(local, p), { deep: true })

/** Determine current type mode from property flags. */
const typeMode = ref<'literal' | 'shape' | 'enum' | 'uri'>(
  isLiteral(props.prop) ? 'literal'
    : isNestedShape(props.prop) ? 'shape'
    : isEnumeration(props.prop) ? 'enum'
    : 'uri'
)

const otherShapes = computed(() =>
  store.shapeList.filter(s => s.id !== props.shapeId)
)
const enumerations = computed(() => store.enumerationList)

const typeLabel = computed(() => {
  if (typeMode.value === 'literal' && local.datatype) return XSD_LABELS[local.datatype] ?? local.datatype
  if (typeMode.value === 'shape' && local.nodeShapeRef) {
    return `→ ${store.shapes.get(local.nodeShapeRef)?.name ?? local.nodeShapeRef}`
  }
  if (typeMode.value === 'enum' && local.enumerationRef) {
    return `enum: ${store.enumerations.get(local.enumerationRef)?.name ?? local.enumerationRef}`
  }
  if (typeMode.value === 'uri') return 'URI'
  return '?'
})

const cardLabel = computed(() => cardinalityLabel(local))
const cardClass = computed(() => {
  switch (cardLabel.value) {
    case 'required': return 'card-required'
    case 'list': return 'card-list'
    default: return 'card-optional'
  }
})

function onTypeModeChange() {
  // Clear the other type flags
  local.datatype = undefined
  local.nodeShapeRef = undefined
  local.enumerationRef = undefined
  local.uri = false

  if (typeMode.value === 'literal') {
    local.datatype = XSD.STRING
  } else if (typeMode.value === 'uri') {
    local.uri = true
  }
  save()
}

function save() {
  store.updateProperty(props.shapeId, props.prop.id, { ...local })
}

function toggleExpand() {
  expanded.value = !expanded.value
}
</script>

<style scoped>
.prop-editor {
  @apply border border-gray-200 rounded mb-1 overflow-hidden;
}
.prop-summary {
  @apply flex items-center gap-2 px-3 py-2 bg-white hover:bg-gray-50 cursor-pointer;
}
.prop-name-text { @apply flex-1 font-medium text-gray-800 truncate text-sm; }
.prop-type-text { @apply text-xs text-gray-500 font-mono truncate max-w-[80px]; }
.prop-card-text { @apply text-xs px-1.5 py-0.5 rounded-full font-medium shrink-0; }
.card-required  { @apply bg-red-100 text-red-700; }
.card-optional  { @apply bg-gray-100 text-gray-600; }
.card-list      { @apply bg-purple-100 text-purple-700; }
.prop-actions   { @apply flex items-center gap-1 ml-auto; }
.icon-btn       { @apply text-gray-400 hover:text-gray-700 text-xs px-1 cursor-pointer; }
.expand-icon    { @apply text-gray-400 text-xs; }

.prop-form      { @apply bg-gray-50 px-3 py-2 border-t border-gray-200 space-y-2; }
.form-row       { @apply flex items-center gap-2; }
.form-label     { @apply text-xs text-gray-600 w-20 shrink-0; }
.form-input     { @apply flex-1 border border-gray-300 rounded px-2 py-1 text-sm focus:outline-none focus:ring-1 focus:ring-blue-400; }
.form-select    { @apply flex-1 border border-gray-300 rounded px-2 py-1 text-sm focus:outline-none focus:ring-1 focus:ring-blue-400 bg-white; }
</style>
