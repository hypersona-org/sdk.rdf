<template>
  <div class="prop-editor">
    <!-- Row summary (collapsed) -->
    <div class="prop-summary" @click="toggleExpand">
      <span class="prop-name-text">{{ prop.name || '(unnamed)' }}</span>
      <span class="prop-type-text">{{ typeLabel }}</span>
      <HBadge :variant="cardBadgeVariant" class="card-badge">{{ cardLabel }}</HBadge>
      <div class="prop-actions">
        <HTooltip content="Move up" placement="top">
          <HButton variant="icon" size="sm" aria-label="Move up" @click.stop="emit('moveUp')">&#x25B2;</HButton>
        </HTooltip>
        <HTooltip content="Move down" placement="top">
          <HButton variant="icon" size="sm" aria-label="Move down" @click.stop="emit('moveDown')">&#x25BC;</HButton>
        </HTooltip>
        <HTooltip content="Delete property" placement="top">
          <HButton variant="icon" size="sm" aria-label="Delete property" @click.stop="emit('remove')">&#x2715;</HButton>
        </HTooltip>
        <span class="expand-icon">{{ expanded ? '&#x25B4;' : '&#x25BE;' }}</span>
      </div>
    </div>

    <!-- Expanded form -->
    <div v-if="expanded" class="prop-form">
      <HInput v-model="local.name" label="Name" placeholder="propertyName" @change="save" />
      <HInput v-model="local.pathIri" label="Path IRI" placeholder="https://example.org/predicate" @change="save" />

      <HSelect
        v-model="typeMode"
        label="Type"
        :options="typeModeOptions"
        @change="onTypeModeChange"
      />

      <HSelect
        v-if="typeMode === 'literal'"
        v-model="local.datatype"
        label="XSD type"
        :options="xsdOptions"
        @change="save"
      />

      <HSelect
        v-if="typeMode === 'shape'"
        v-model="local.nodeShapeRef"
        label="Shape"
        :options="shapeOptions"
        placeholder="-- select --"
        @change="save"
      />

      <HSelect
        v-if="typeMode === 'enum'"
        v-model="local.enumerationRef"
        label="Enumeration"
        :options="enumOptions"
        placeholder="-- select --"
        @change="save"
      />

      <HInput
        :model-value="local.minCount?.toString() ?? ''"
        label="Min count"
        placeholder="0"
        @change="(e: Event) => { local.minCount = parseInt((e.target as HTMLInputElement).value) || 0; save() }"
      />
      <HInput
        :model-value="local.maxCount?.toString() ?? ''"
        label="Max count"
        placeholder="-1 (unbounded)"
        @change="(e: Event) => { local.maxCount = parseInt((e.target as HTMLInputElement).value); save() }"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, reactive, watch } from 'vue'
import { HBadge, HButton, HInput, HSelect, HTooltip } from '@thundr-be/hypersona-ui'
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
const typeMode = ref<string>(
  isLiteral(props.prop) ? 'literal'
    : isNestedShape(props.prop) ? 'shape'
    : isEnumeration(props.prop) ? 'enum'
    : 'uri'
)

const typeModeOptions = [
  { label: 'Literal (XSD)', value: 'literal' },
  { label: 'Shape reference', value: 'shape' },
  { label: 'Enumeration', value: 'enum' },
  { label: 'External URI', value: 'uri' },
]

const xsdOptions = computed(() =>
  Object.entries(XSD_LABELS).map(([iri, label]) => ({ label, value: iri }))
)

const shapeOptions = computed(() =>
  store.shapeList
    .filter(s => s.id !== props.shapeId)
    .map(s => ({ label: s.name, value: s.id }))
)

const enumOptions = computed(() =>
  store.enumerationList.map(e => ({ label: e.name, value: e.id }))
)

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
const cardBadgeVariant = computed(() => {
  switch (cardLabel.value) {
    case 'required': return 'peach'
    case 'list': return 'purple'
    default: return 'grey'
  }
})

function onTypeModeChange() {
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
  border: 1px solid #e5e7eb;
  border-radius: 0.375rem;
  margin-bottom: 0.25rem;
  overflow: hidden;
}
.prop-summary {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.5rem 0.75rem;
  background: white;
  cursor: pointer;
}
.prop-summary:hover { background: #f9fafb; }

.prop-name-text { flex: 1; font-weight: 500; color: #1f2937; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 0.875rem; }
.prop-type-text { font-size: 0.75rem; color: #6b7280; font-family: monospace; overflow: hidden; text-overflow: ellipsis; max-width: 80px; }
.card-badge { flex-shrink: 0; }
.prop-actions { display: flex; align-items: center; gap: 0.25rem; margin-left: auto; }
.expand-icon { color: #9ca3af; font-size: 0.75rem; }

.prop-form { background: #f9fafb; padding: 0.75rem; border-top: 1px solid #e5e7eb; display: flex; flex-direction: column; gap: 0.5rem; }
</style>
