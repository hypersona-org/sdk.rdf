<template>
  <div class="shape-editor">
    <div class="editor-header">
      <span class="editor-badge">Shape</span>
      <span class="editor-title">{{ shape.name }}</span>
      <button @click="onDelete" class="delete-btn" title="Delete shape">&#x1F5D1;</button>
    </div>

    <div class="editor-body">
      <!-- Basic fields -->
      <section class="section">
        <div class="form-row">
          <label class="form-label">Name</label>
          <input v-model="name" class="form-input" @change="saveBasic" placeholder="ShapeName" />
        </div>
        <div class="form-row">
          <label class="form-label">Shape IRI</label>
          <input class="form-input font-mono text-xs text-gray-500" :value="shape.id" readonly />
        </div>
        <div class="form-row">
          <label class="form-label">Target class</label>
          <input v-model="targetClass" class="form-input font-mono text-xs" @change="saveBasic" placeholder="https://example.org/MyClass" />
        </div>
        <div class="form-row">
          <label class="form-label">Extends</label>
          <select v-model="extendsShape" class="form-select" @change="saveBasic">
            <option value="">— none —</option>
            <option v-for="s in otherShapes" :key="s.id" :value="s.id">{{ s.name }}</option>
          </select>
        </div>
      </section>

      <!-- JSON-LD contexts -->
      <section class="section">
        <div class="section-title">JSON-LD Contexts</div>
        <div v-for="(_ctx, i) in jsonLdContexts" :key="i" class="context-row">
          <input
            v-model="jsonLdContexts[i]"
            class="form-input font-mono text-xs"
            @change="saveContexts"
            placeholder="https://example.org/context.jsonld"
          />
          <button @click="removeContext(i)" class="icon-btn text-red-400">&#x2715;</button>
        </div>
        <button @click="addContext" class="add-btn">+ Add context</button>
      </section>

      <!-- Properties -->
      <section class="section">
        <div class="section-title flex items-center justify-between">
          <span>Properties ({{ shape.properties.length }})</span>
          <button @click="onAddProperty" class="add-btn">+ Add</button>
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
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useOntologyStore } from '../store/ontology'
import type { HsdShape } from '../model/types'
import PropertyEditor from './PropertyEditor.vue'
import { XSD } from '../model/constants'

const props = defineProps<{ shape: HsdShape }>()

const store = useOntologyStore()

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

const otherShapes = computed(() =>
  store.shapeList.filter(s => s.id !== props.shape.id)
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

function onDelete() {
  if (confirm(`Delete shape "${props.shape.name}"?`)) {
    store.removeShape(props.shape.id)
  }
}
</script>

<style scoped>
.shape-editor { @apply flex flex-col h-full; }
.editor-header {
  @apply flex items-center gap-2 bg-blue-700 text-white px-4 py-2 shrink-0;
}
.editor-badge {
  @apply text-xs bg-blue-500 px-1.5 py-0.5 rounded font-medium uppercase tracking-wide;
}
.editor-title  { @apply flex-1 font-semibold truncate; }
.delete-btn    { @apply ml-auto text-blue-200 hover:text-white cursor-pointer text-base; }

.editor-body   { @apply flex-1 overflow-y-auto p-3 space-y-4; }
.section       { @apply space-y-2; }
.section-title { @apply text-xs font-semibold text-gray-500 uppercase tracking-wide mb-1; }

.form-row      { @apply flex items-center gap-2; }
.form-label    { @apply text-xs text-gray-600 w-24 shrink-0; }
.form-input {
  @apply flex-1 border border-gray-300 rounded px-2 py-1 text-sm focus:outline-none focus:ring-1 focus:ring-blue-400;
}
.form-select {
  @apply flex-1 border border-gray-300 rounded px-2 py-1 text-sm focus:outline-none focus:ring-1 focus:ring-blue-400 bg-white;
}

.context-row   { @apply flex items-center gap-2; }
.icon-btn      { @apply text-sm hover:opacity-80 cursor-pointer; }
.add-btn       { @apply text-xs text-blue-600 hover:text-blue-800 cursor-pointer font-medium; }
</style>
