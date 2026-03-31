<template>
  <HModal
    :model-value="modelValue"
    :title="title"
    size="sm"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <p class="confirm-message">{{ message }}</p>
    <template #footer>
      <HButton variant="ghost" size="sm" @click="emit('update:modelValue', false)">Cancel</HButton>
      <HButton :variant="confirmVariant" size="sm" @click="onConfirm">{{ confirmLabel }}</HButton>
    </template>
  </HModal>
</template>

<script setup lang="ts">
import { HModal, HButton } from '@thundr-be/hypersona-ui'

defineProps<{
  modelValue: boolean
  title: string
  message: string
  confirmLabel?: string
  confirmVariant?: 'danger' | 'primary' | 'warm'
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  confirm: []
}>()

function onConfirm() {
  emit('confirm')
  emit('update:modelValue', false)
}
</script>

<style scoped>
.confirm-message {
  font-size: 0.875rem;
  color: var(--color-gray-700, #374151);
  margin: 0;
}
</style>
