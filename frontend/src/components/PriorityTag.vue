<script setup>
import { computed } from 'vue'
import { PRIORITY_META } from '@/constants/dict'

const props = defineProps({
  value: { type: [Number, String], default: 2 },
})

const meta = computed(
  () => PRIORITY_META[Number(props.value)] || { label: String(props.value ?? '—'), color: '#475569', bg: '#f1f5f9' }
)
</script>

<template>
  <span class="priority-pill" :style="{ color: meta.color, background: meta.bg }">{{ meta.label }}</span>
</template>

<style scoped>
.priority-pill {
  display: inline-block;
  padding: 1px 9px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 600;
  line-height: 20px;
  white-space: nowrap;
}
</style>