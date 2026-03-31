<template>
  <div class="app-shell">
    <!-- Top toolbar -->
    <Toolbar
      @imported="onImported"
      @added="onNodeAdded"
    />

    <div class="app-body">
      <!-- Vue Flow canvas -->
      <div class="canvas-area">
        <VueFlow
          :nodes="nodes"
          :edges="edges"
          :node-types="nodeTypes"
          :default-edge-options="defaultEdgeOptions"
          :min-zoom="0.2"
          :max-zoom="2"
          fit-view-on-init
          class="h-full w-full"
          @node-click="onNodeClick"
          @pane-click="onPaneClick"
          @node-drag-stop="onNodeDragStop"
        >
          <Background pattern-color="#d1d5db" :gap="20" />
          <Controls />
          <MiniMap
            :node-color="minimapNodeColor"
            :node-stroke-color="minimapNodeColor"
            :mask-color="'rgba(0,0,0,0.06)'"
          />
        </VueFlow>

        <!-- Empty state hint -->
        <div v-if="nodes.length === 0" class="empty-hint">
          <div class="empty-icon">&#x1F5C2;</div>
          <HHeading :level="4" class="empty-title">No shapes yet</HHeading>
          <HText class="empty-sub">Use the toolbar to <strong>Import</strong> a .ttl file or load the <strong>Demo</strong>, then add shapes and enumerations.</HText>
        </div>
      </div>

      <!-- Right sidebar: editor panel -->
      <Transition name="slide">
        <div v-if="selectedShape || selectedEnumeration" class="sidebar">
          <ShapeEditor
            v-if="selectedShape"
            :key="selectedShape.id"
            :shape="selectedShape"
          />
          <EnumerationEditor
            v-else-if="selectedEnumeration"
            :key="selectedEnumeration.id"
            :enumeration="selectedEnumeration"
          />
        </div>
      </Transition>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, markRaw, nextTick } from 'vue'
import { VueFlow, useVueFlow } from '@vue-flow/core'
import { Background } from '@vue-flow/background'
import { Controls } from '@vue-flow/controls'
import { MiniMap } from '@vue-flow/minimap'

import { HHeading, HText } from '@thundr-be/hypersona-ui'
import Toolbar from './panels/Toolbar.vue'
import ShapeEditor from './panels/ShapeEditor.vue'
import EnumerationEditor from './panels/EnumerationEditor.vue'
import ShapeNode from './graph/ShapeNode.vue'
import EnumerationNode from './graph/EnumerationNode.vue'
import { useGraphLayout } from './graph/useGraphLayout'
import { useOntologyStore } from './store/ontology'

const store = useOntologyStore()
const { nodes, edges, onNodeDragStop, resetPositions } = useGraphLayout()
const { fitView } = useVueFlow()

// ── Node types registered for Vue Flow ────────────────────────────────────────
const nodeTypes = {
  shape: markRaw(ShapeNode),
  enumeration: markRaw(EnumerationNode),
}

// ── Default edge options ──────────────────────────────────────────────────────
const defaultEdgeOptions = {
  type: 'smoothstep',
  animated: false,
}

// ── Selected entity (from store) ─────────────────────────────────────────────
const selectedShape = computed(() => store.selectedShape)
const selectedEnumeration = computed(() => store.selectedEnumeration)

// ── Node interaction ─────────────────────────────────────────────────────────

function onNodeClick(event: { node: { id: string } }): void {
  store.selectNode(event.node.id)
}

function onPaneClick() {
  store.selectNode(null)
}

// ── Import handler ────────────────────────────────────────────────────────────

async function onImported() {
  resetPositions()
  await nextTick()
  fitView({ padding: 0.1, duration: 400 })
}

// ── New node added → select it ────────────────────────────────────────────────

async function onNodeAdded(id: string) {
  await nextTick()
  store.selectNode(id)
}

// ── MiniMap coloring ──────────────────────────────────────────────────────────

function minimapNodeColor(node: { type?: string }): string {
  return node.type === 'enumeration' ? '#10b981' : '#3b82f6'
}
</script>

<style>
/* Import Vue Flow styles globally */
@import '@vue-flow/core/dist/style.css';
@import '@vue-flow/core/dist/theme-default.css';
@import '@vue-flow/controls/dist/style.css';
@import '@vue-flow/minimap/dist/style.css';
</style>

<style scoped>
@reference "tailwindcss";

.app-shell {
  @apply flex flex-col h-screen w-screen overflow-hidden font-sans;
}
.app-body {
  @apply flex flex-1 overflow-hidden;
}
.canvas-area {
  @apply relative flex-1 overflow-hidden bg-gray-50;
}

/* Empty state overlay */
.empty-hint {
  @apply absolute inset-0 flex flex-col items-center justify-center pointer-events-none;
}
.empty-icon  { @apply text-5xl mb-3 opacity-30; }
.empty-title { @apply text-xl font-semibold text-gray-400; }
.empty-sub   { @apply text-sm text-gray-400 text-center max-w-xs mt-1; }

/* Right sidebar */
.sidebar {
  @apply w-80 border-l border-gray-200 bg-white flex flex-col overflow-hidden shrink-0 shadow-lg;
}

/* Slide transition */
.slide-enter-active, .slide-leave-active {
  transition: transform 0.2s ease, opacity 0.2s ease;
}
.slide-enter-from, .slide-leave-to {
  transform: translateX(20px);
  opacity: 0;
}
</style>
