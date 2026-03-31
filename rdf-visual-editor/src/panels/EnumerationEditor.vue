<template>
  <div class="enum-editor">
    <div class="editor-header">
      <span class="editor-type-pill">Enum</span>
      <span class="editor-title">{{ enumeration.name }}</span>
      <HTooltip content="Delete enumeration" placement="bottom">
        <HButton variant="icon" aria-label="Delete enumeration" @click="confirmDeleteVisible = true">
          <svg xmlns="http://www.w3.org/2000/svg" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg>
        </HButton>
      </HTooltip>
    </div>

    <div class="editor-body">
      <section class="section">
        <HInput v-model="name" label="Name" placeholder="EnumerationName" @change="saveName" />
        <HInput :model-value="enumeration.id" label="IRI" disabled class="font-mono-input" />
      </section>

      <section class="section">
        <div class="section-header">
          <HHeading :level="6" class="section-title">Members ({{ enumeration.members.length }})</HHeading>
          <HButton variant="ghost" size="sm" @click="onAddMember">+ Add member</HButton>
        </div>

        <div
          v-for="member in enumeration.members"
          :key="member.id"
          class="member-row"
        >
          <HInput
            :model-value="member.name"
            placeholder="memberName"
            @change="(e: Event) => store.updateMember(enumeration.id, member.id, { name: (e.target as HTMLInputElement).value })"
          />
          <HInput
            :model-value="member.id"
            placeholder="IRI"
            disabled
            title="Member IRI (read-only)"
            class="font-mono-input"
          />
          <HTooltip content="Remove member" placement="left">
            <HButton variant="icon" aria-label="Remove member" @click="store.removeMember(enumeration.id, member.id)">
              &#x2715;
            </HButton>
          </HTooltip>
        </div>

        <div v-if="enumeration.members.length === 0" class="empty-members">
          No members yet
        </div>
      </section>
    </div>

    <ConfirmDialog
      v-model="confirmDeleteVisible"
      title="Delete enumeration"
      :message="`Delete enumeration &quot;${enumeration.name}&quot;? This cannot be undone.`"
      confirm-label="Delete"
      confirm-variant="danger"
      @confirm="store.removeEnumeration(enumeration.id)"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { HButton, HInput, HHeading, HTooltip } from '@thundr-be/hypersona-ui'
import { useOntologyStore } from '../store/ontology'
import type { HsdEnumeration } from '../model/types'
import ConfirmDialog from './ConfirmDialog.vue'

const props = defineProps<{ enumeration: HsdEnumeration }>()
const store = useOntologyStore()

const confirmDeleteVisible = ref(false)
const name = ref(props.enumeration.name)

watch(() => props.enumeration.name, n => { name.value = n })

function saveName() {
  store.updateEnumeration(props.enumeration.id, { name: name.value })
}

function onAddMember() {
  const idx = props.enumeration.members.length + 1
  store.addMember(props.enumeration.id, { name: `value${idx}` })
}
</script>

<style scoped>
.enum-editor { display: flex; flex-direction: column; height: 100%; }
.editor-header {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  background: #065f46;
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

.editor-body  { flex: 1; overflow-y: auto; padding: 0.75rem; display: flex; flex-direction: column; gap: 1rem; }
.section      { display: flex; flex-direction: column; gap: 0.5rem; }
.section-title { margin: 0 0 0.25rem; text-transform: uppercase; letter-spacing: 0.05em; color: #6b7280; }
.section-header { display: flex; align-items: center; justify-content: space-between; }

.member-row { display: flex; align-items: center; gap: 0.5rem; }
.empty-members { font-size: 0.75rem; color: #9ca3af; font-style: italic; padding: 0.25rem 0; }
.font-mono-input :deep(input) { font-family: monospace; font-size: 0.75rem; color: #6b7280; }
</style>
