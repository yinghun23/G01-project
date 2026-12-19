<script setup>
import { computed } from 'vue'
import { STATUS_META } from '@/constants/dict'

const props = defineProps({
  status: { type: String, default: '' },
})

const meta = computed(
  () => STATUS_META[props.status] || { label: props.status || '未知', color: '#475569', bg: '#f1f5f9' }
)
</script>

<template>
  <span class="status-pill" :style="{ color: meta.color, background: meta.bg }">
    <i class="status-dot" :style="{ background: meta.color }" />
    {{ meta.label }}
  </span>
</template>

<style scoped>
.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  line-height: 20px;
  white-space: nowrap;
}
.status-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
}
</style>