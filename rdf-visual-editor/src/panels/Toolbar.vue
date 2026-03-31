<template>
  <HNav :fixed="false">
    <template #logo>
      <HLogo variant="full" size="md" service="schemahub" color-scheme="light" />
    </template>

    <!-- Center: file operations and add actions -->
    <div class="toolbar-center">
      <!-- Import -->
      <HButton variant="ghost" size="sm" @click="triggerFileInput" title="Import Turtle file">
        <span>&#x1F4C2;</span>
        <span>Import .ttl</span>
      </HButton>
      <input ref="fileInputRef" type="file" accept=".ttl,.turtle" class="hidden" @change="onFileImport" />

      <!-- Load demo -->
      <HButton variant="ghost" size="sm" @click="loadDemo" title="Load sample ontology">
        Demo
      </HButton>

      <div class="toolbar-divider" />

      <!-- Add shape -->
      <HButton variant="primary" size="sm" @click="addShape" title="Add new shape">
        <span>&#x2795;</span>
        <span>Shape</span>
      </HButton>

      <!-- Add enumeration -->
      <HButton variant="secondary" size="sm" @click="addEnumeration" title="Add new enumeration">
        <span>&#x2795;</span>
        <span>Enum</span>
      </HButton>

      <div class="toolbar-divider" />

      <HBadge variant="grey">
        {{ store.shapeList.length }} shapes &middot; {{ store.enumerationList.length }} enums
      </HBadge>
    </div>

    <template #actions>
      <!-- Clear -->
      <HButton variant="danger" size="sm" @click="onClear" title="Clear canvas">
        Clear
      </HButton>

      <div class="toolbar-divider" />

      <!-- Export -->
      <HButton variant="warm" size="sm" @click="exportTurtle" title="Export to Turtle file">
        <span>&#x1F4BE;</span>
        <span>Export .ttl</span>
      </HButton>
    </template>
  </HNav>

  <!-- Toast for errors -->
  <HToast
    v-if="toastMessage"
    v-model="toastVisible"
    :message="toastMessage"
    :variant="toastVariant"
    position="top-right"
    @update:model-value="onToastClose"
  />
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { HNav, HButton, HBadge, HToast, HLogo } from '@thundr-be/hypersona-ui'
import { useOntologyStore } from '../store/ontology'

const store = useOntologyStore()

const emit = defineEmits<{
  imported: []
  added: [id: string]
}>()

// ── Toast state ──────────────────────────────────────────────────────────────

const toastMessage = ref('')
const toastVariant = ref<'error' | 'success' | 'info' | 'warning'>('error')
const toastVisible = ref(false)

function showToast(message: string, variant: 'error' | 'success' | 'info' | 'warning' = 'error') {
  toastMessage.value = message
  toastVariant.value = variant
  toastVisible.value = true
}

function onToastClose(value: boolean) {
  if (!value) {
    toastVisible.value = false
    toastMessage.value = ''
  }
}

// ── Import ──────────────────────────────────────────────────────────────────

const fileInputRef = ref<HTMLInputElement | null>(null)

function triggerFileInput() {
  fileInputRef.value?.click()
}

async function onFileImport(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  const text = await file.text()
  try {
    await store.importFromTurtle(text)
    emit('imported')
  } catch (err) {
    showToast(`Import failed: ${(err as Error).message}`)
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
    showToast(`Failed to load demo: ${(err as Error).message}`)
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
.toolbar-center { display: flex; align-items: center; gap: 0.5rem; }
.toolbar-divider { width: 1px; height: 1.5rem; background: var(--color-gray-200, #e5e7eb); margin: 0 0.25rem; }
</style>
