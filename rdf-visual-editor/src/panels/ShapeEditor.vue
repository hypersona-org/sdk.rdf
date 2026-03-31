<template>
  <div class="shape-editor">
    <div class="editor-header">
      <span class="editor-type-pill">Shape</span>
      <span class="editor-title">{{ shape.name }}</span>
      <HTooltip content="Delete shape" placement="bottom">
        <HButton variant="icon" aria-label="Delete shape" @click="confirmDeleteVisible = true">
          <svg xmlns="http://www.w3.org/2000/svg" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg>
        </HButton>
      </HTooltip>
    </div>

    <div class="editor-body">
      <!-- Basic fields -->
      <section class="section">
        <HInput v-model="name" label="Name" placeholder="ShapeName" @change="saveBasic" />
        <HInput :model-value="shape.id" label="Shape IRI" disabled class="font-mono-input" />
        <HInput v-model="targetClass" label="Target class" placeholder="https://example.org/MyClass" @change="saveBasic" />
        <HSelect
          v-model="extendsShape"
          label="Extends"
          :options="extendsOptions"
          placeholder="— none —"
          @change="saveBasic"
        />
      </section>

      <!-- JSON-LD contexts -->
      <section class="section">
        <HHeading :level="6" class="section-title">JSON-LD Contexts</HHeading>
        <div v-for="(_ctx, i) in jsonLdContexts" :key="i" class="context-row">
          <HInput
            v-model="jsonLdContexts[i]"
            placeholder="https://example.org/context.jsonld"
            @change="saveContexts"
          />
          <HTooltip content="Remove context" placement="left">
            <HButton variant="icon" aria-label="Remove context" @click="removeContext(i)">&#x2715;</HButton>
          </HTooltip>
        </div>
        <HButton variant="ghost" size="sm" @click="addContext">+ Add context</HButton>
      </section>

      <!-- Properties -->
      <section class="section">
        <div class="section-header">
          <HHeading :level="6" class="section-title">Properties ({{ shape.properties.length }})</HHeading>
          <HButton variant="ghost" size="sm" @click="onAddProperty">+ Add</HButton>
        </div>
        <PropertyEditor
          v-for="prop in shape.properties"
          :key="prop.id"
          :shape-id="shape.id"
          :prop="prop"
          @remove="store.removeProperty(shape.id, prop.id)"
          @move-up="store.moveProperty(shape.id, prop.id, 'up')"
          @move-down="store.moveProperty(shape.id, prop.id, 'down')"
        />
      </section>
    </div>

    <ConfirmDialog
      v-model="confirmDeleteVisible"
      title="Delete shape"
      :message="`Delete shape &quot;${shape.name}&quot;? This cannot be undone.`"
      confirm-label="Delete"
      confirm-variant="danger"
      @confirm="store.removeShape(shape.id)"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { HButton, HInput, HSelect, HHeading, HTooltip } from '@thundr-be/hypersona-ui'
import { useOntologyStore } from '../store/ontology'
import type { HsdShape } from '../model/types'
import PropertyEditor from './PropertyEditor.vue'
import ConfirmDialog from './ConfirmDialog.vue'
import { XSD } from '../model/constants'

const props = defineProps<{ shape: HsdShape }>()

const store = useOntologyStore()

const confirmDeleteVisible = ref(false)

// Local editable state
const name = ref(props.shape.name)
const targetClass = ref(props.shape.targetClass ?? '')
const extendsShape = ref(props.shape.extendsShape ?? '')
const jsonLdContexts = ref<string[]>([...props.shape.jsonLdContexts])

// Sync when shape changes externally
watch(() => props.shape, (s) => {
  name.value = s.name
  targetClass.value = s.targetClass ?? ''
  extendsShape.value = s.extendsShape ?? ''
  jsonLdContexts.value = [...s.jsonLdContexts]
}, { deep: true })

const extendsOptions = computed(() =>
  store.shapeList
    .filter(s => s.id !== props.shape.id)
    .map(s => ({ label: s.name, value: s.id }))
)

function saveBasic() {
  store.updateShape(props.shape.id, {
    name: name.value,
    targetClass: targetClass.value || undefined,
    extendsShape: extendsShape.value || undefined,
  })
}

function saveContexts() {
  store.updateShape(props.shape.id, {
    jsonLdContexts: jsonLdContexts.value.filter(Boolean),
  })
}

function addContext() {
  jsonLdContexts.value.push('')
}

function removeContext(i: number) {
  jsonLdContexts.value.splice(i, 1)
  saveContexts()
}

function onAddProperty() {
  const baseName = `prop${props.shape.properties.length + 1}`
  store.addProperty(props.shape.id, {
    name: baseName,
    datatype: XSD.STRING,
    minCount: 0,
    maxCount: 1,
  })
}
</script>

<style scoped>
.shape-editor { display: flex; flex-direction: column; height: 100%; }
.editor-header {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  background: #1d4ed8;
  color: white;
  padding: 0.5rem 1rem;
  flex-shrink: 0;
}
.editor-type-pill {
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
.editor-title { flex: 1; font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.editor-body { flex: 1; overflow-y: auto; padding: 0.75rem; display: flex; flex-direction: column; gap: 1rem; }
.section { display: flex; flex-direction: column; gap: 0.5rem; }
.section-title { margin: 0 0 0.25rem; text-transform: uppercase; letter-spacing: 0.05em; color: #6b7280; }
.section-header { display: flex; align-items: center; justify-content: space-between; }

.context-row { display: flex; align-items: center; gap: 0.5rem; }
.font-mono-input :deep(input) { font-family: monospace; font-size: 0.75rem; color: #6b7280; }
</style>
