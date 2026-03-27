<template>
  <div class="toolbar">
    <!-- Brand -->
    <div class="brand">
      <span class="brand-icon">&#x1F5C2;</span>
      <span class="brand-text">RDF Visual Editor</span>
    </div>

    <div class="toolbar-divider" />

    <!-- Import -->
    <label class="toolbar-btn" title="Import Turtle file">
      <input type="file" accept=".ttl,.turtle" class="hidden" @change="onFileImport" />
      <span>&#x1F4C2;</span>
      <span>Import .ttl</span>
    </label>

    <!-- Load demo -->
    <button class="toolbar-btn-secondary" @click="loadDemo" title="Load sample ontology">
      Demo
    </button>

    <div class="toolbar-divider" />

    <!-- Add shape -->
    <button class="toolbar-btn-blue" @click="addShape" title="Add new shape">
      <span>&#x2795;</span>
      <span>Shape</span>
    </button>

    <!-- Add enumeration -->
    <button class="toolbar-btn-green" @click="addEnumeration" title="Add new enumeration">
      <span>&#x2795;</span>
      <span>Enum</span>
    </button>

    <div class="toolbar-divider" />

    <!-- Stats -->
    <span class="stats-text">
      {{ store.shapeList.length }} shapes &middot; {{ store.enumerationList.length }} enums
    </span>

    <div class="flex-1" />

    <!-- Clear -->
    <button class="toolbar-btn-secondary text-red-500 hover:text-red-700" @click="onClear" title="Clear canvas">
      Clear
    </button>

    <div class="toolbar-divider" />

    <!-- Export -->
    <button class="toolbar-btn-export" @click="exportTurtle" title="Export to Turtle file">
      <span>&#x1F4BE;</span>
      <span>Export .ttl</span>
    </button>
  </div>
</template>

<script setup lang="ts">
import { useOntologyStore } from '../store/ontology'

const store = useOntologyStore()

const emit = defineEmits<{
  imported: []
  added: [id: string]
}>()

// ── Import ──────────────────────────────────────────────────────────────────

async function onFileImport(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  const text = await file.text()
  try {
    await store.importFromTurtle(text)
    emit('imported')
  } catch (err) {
    alert(`Import failed: ${(err as Error).message}`)
  }
  // Reset input so the same file can be re-imported
  input.value = ''
}

async function loadDemo() {
  try {
    const response = await fetch('./sample-ontology.ttl')
    if (!response.ok) throw new Error(`HTTP ${response.status}`)
    const text = await response.text()
    await store.importFromTurtle(text)
    emit('imported')
  } catch (err) {
    alert(`Failed to load demo: ${(err as Error).message}`)
  }
}

// ── Add nodes ───────────────────────────────────────────────────────────────

function addShape() {
  const shape = store.addShape()
  emit('added', shape.id)
}

function addEnumeration() {
  const enumeration = store.addEnumeration()
  emit('added', enumeration.id)
}

// ── Export ──────────────────────────────────────────────────────────────────

function exportTurtle() {
  const turtle = store.exportToTurtle()
  const blob = new Blob([turtle], { type: 'text/turtle' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'ontology.ttl'
  a.click()
  URL.revokeObjectURL(url)
}

// ── Clear ────────────────────────────────────────────────────────────────────

function onClear() {
  if (store.shapeList.length === 0 && store.enumerationList.length === 0) return
  if (confirm('Clear all shapes and enumerations?')) {
    store.clear()
  }
}
</script>

<style scoped>
.toolbar {
  @apply flex items-center gap-2 px-4 py-2 bg-white border-b border-gray-200 shadow-sm h-12 shrink-0 select-none;
}
.brand         { @apply flex items-center gap-1.5 font-semibold text-gray-800; }
.brand-icon    { @apply text-lg; }
.brand-text    { @apply text-sm; }
.toolbar-divider { @apply w-px h-6 bg-gray-200 mx-1; }
.stats-text    { @apply text-xs text-gray-400; }

.toolbar-btn {
  @apply flex items-center gap-1 px-2.5 py-1.5 rounded text-sm text-gray-600 hover:bg-gray-100 cursor-pointer transition-colors;
}
.toolbar-btn-secondary {
  @apply px-2.5 py-1.5 rounded text-sm text-gray-600 hover:bg-gray-100 cursor-pointer transition-colors;
}
.toolbar-btn-blue {
  @apply flex items-center gap-1 px-2.5 py-1.5 rounded text-sm bg-blue-50 text-blue-700 hover:bg-blue-100 cursor-pointer transition-colors font-medium;
}
.toolbar-btn-green {
  @apply flex items-center gap-1 px-2.5 py-1.5 rounded text-sm bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer transition-colors font-medium;
}
.toolbar-btn-export {
  @apply flex items-center gap-1 px-3 py-1.5 rounded text-sm bg-gray-800 text-white hover:bg-gray-700 cursor-pointer transition-colors font-medium;
}
</style>
