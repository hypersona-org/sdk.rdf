<template>
  <div class="enum-editor">
    <div class="editor-header">
      <span class="editor-badge">Enum</span>
      <span class="editor-title">{{ enumeration.name }}</span>
      <button @click="onDelete" class="delete-btn" title="Delete enumeration">&#x1F5D1;</button>
    </div>

    <div class="editor-body">
      <section class="section">
        <div class="form-row">
          <label class="form-label">Name</label>
          <input v-model="name" class="form-input" @change="saveName" placeholder="EnumerationName" />
        </div>
        <div class="form-row">
          <label class="form-label">IRI</label>
          <input class="form-input font-mono text-xs text-gray-500" :value="enumeration.id" readonly />
        </div>
      </section>

      <section class="section">
        <div class="section-title flex items-center justify-between">
          <span>Members ({{ enumeration.members.length }})</span>
          <button @click="onAddMember" class="add-btn">+ Add member</button>
        </div>

        <div
          v-for="member in enumeration.members"
          :key="member.id"
          class="member-row"
        >
          <input
            :value="member.name"
            class="form-input"
            placeholder="memberName"
            @change="(e) => store.updateMember(enumeration.id, member.id, { name: (e.target as HTMLInputElement).value })"
          />
          <input
            :value="member.id"
            class="form-input font-mono text-xs"
            placeholder="IRI"
            readonly
            title="Member IRI (read-only)"
          />
          <button @click="store.removeMember(enumeration.id, member.id)" class="icon-btn text-red-400">
            &#x2715;
          </button>
        </div>

        <div v-if="enumeration.members.length === 0" class="text-xs text-gray-400 italic py-1">
          No members yet
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { useOntologyStore } from '../store/ontology'
import type { HsdEnumeration } from '../model/types'

const props = defineProps<{ enumeration: HsdEnumeration }>()
const store = useOntologyStore()

const name = ref(props.enumeration.name)

watch(() => props.enumeration.name, n => { name.value = n })

function saveName() {
  store.updateEnumeration(props.enumeration.id, { name: name.value })
}

function onAddMember() {
  const idx = props.enumeration.members.length + 1
  store.addMember(props.enumeration.id, { name: `value${idx}` })
}

function onDelete() {
  if (confirm(`Delete enumeration "${props.enumeration.name}"?`)) {
    store.removeEnumeration(props.enumeration.id)
  }
}
</script>

<style scoped>
.enum-editor { @apply flex flex-col h-full; }
.editor-header {
  @apply flex items-center gap-2 bg-emerald-700 text-white px-4 py-2 shrink-0;
}
.editor-badge {
  @apply text-xs bg-emerald-500 px-1.5 py-0.5 rounded font-medium uppercase tracking-wide;
}
.editor-title { @apply flex-1 font-semibold truncate; }
.delete-btn   { @apply ml-auto text-emerald-200 hover:text-white cursor-pointer text-base; }

.editor-body  { @apply flex-1 overflow-y-auto p-3 space-y-4; }
.section      { @apply space-y-2; }
.section-title { @apply text-xs font-semibold text-gray-500 uppercase tracking-wide mb-1; }

.form-row     { @apply flex items-center gap-2; }
.form-label   { @apply text-xs text-gray-600 w-24 shrink-0; }
.form-input {
  @apply flex-1 border border-gray-300 rounded px-2 py-1 text-sm focus:outline-none focus:ring-1 focus:ring-emerald-400;
}
.member-row   { @apply flex items-center gap-2; }
.icon-btn     { @apply text-sm hover:opacity-80 cursor-pointer; }
.add-btn      { @apply text-xs text-emerald-600 hover:text-emerald-800 cursor-pointer font-medium; }
</style>
