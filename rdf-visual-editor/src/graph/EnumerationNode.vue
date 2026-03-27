<template>
  <div
    class="enum-node"
    :class="{ selected: selected }"
    @dblclick.stop="onDblClick"
  >
    <Handle type="target" :position="Position.Left" id="left-target" class="!bg-emerald-500" />
    <Handle type="source" :position="Position.Right" id="right-source" class="!bg-emerald-500" />
    <Handle type="target" :position="Position.Top" id="top-target" class="!bg-emerald-500" />

    <!-- Header -->
    <div class="node-header">
      <span class="node-type-badge">Enum</span>
      <span class="node-title">{{ enumeration.name }}</span>
    </div>

    <!-- Members list -->
    <div class="node-body">
      <div v-if="enumeration.members.length === 0" class="no-members">
        No members
      </div>
      <div
        v-for="member in enumeration.members"
        :key="member.id"
        class="member-row"
        :title="member.id"
      >
        <span class="member-dot">&#x25CF;</span>
        <span class="member-name">{{ member.name }}</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { Handle, Position } from '@vue-flow/core'
import type { NodeProps } from '@vue-flow/core'
import { useOntologyStore } from '../store/ontology'
import type { HsdEnumeration } from '../model/types'

interface EnumNodeData {
  enumeration: HsdEnumeration
}

const props = defineProps<NodeProps<EnumNodeData>>()
const emit = defineEmits<{ dblclick: [] }>()

const store = useOntologyStore()

const enumeration = computed(() => props.data.enumeration)
const selected = computed(() => store.selectedNodeId === enumeration.value.id)

function onDblClick() {
  store.selectNode(enumeration.value.id)
  emit('dblclick')
}
</script>

<style scoped>
.enum-node {
  @apply bg-emerald-50 border-2 border-emerald-400 rounded-lg shadow-md min-w-[180px] max-w-[280px] text-sm font-sans;
  transition: box-shadow 0.15s, border-color 0.15s;
}
.enum-node.selected {
  @apply border-emerald-700 shadow-lg ring-2 ring-emerald-300;
}
.node-header {
  @apply bg-emerald-700 text-white px-3 py-1.5 rounded-t-md flex items-center gap-2;
}
.node-type-badge {
  @apply text-xs bg-emerald-500 px-1.5 py-0.5 rounded font-medium uppercase tracking-wide;
}
.node-title {
  @apply font-semibold truncate;
}
.node-body {
  @apply divide-y divide-emerald-100;
}
.no-members {
  @apply px-3 py-2 text-gray-400 italic text-xs;
}
.member-row {
  @apply flex items-center gap-2 px-3 py-1 hover:bg-emerald-100 transition-colors;
}
.member-dot {
  @apply text-emerald-500 text-xs;
}
.member-name {
  @apply text-gray-800 font-mono text-xs truncate;
}
</style>
