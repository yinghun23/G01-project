<script setup>
import { formatDateTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'
import PriorityTag from '@/components/PriorityTag.vue'

const props = defineProps({
  list: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  // 'mine' 不显示提交人列；'all' 用于调度台显示提交人
  mode: { type: String, default: 'mine' },
})

const emit = defineEmits(['row-click'])

function handleRowClick(row) {
  emit('row-click', row)
}
</script>

<template>
  <el-table
    v-loading="loading"
    :data="list"
    stripe
    style="width: 100%"
    row-class-name="clickable-row"
    @row-click="handleRowClick"
  >
    <el-table-column label="工单号" prop="ticketNo" width="176">
      <template #default="{ row }">
        <span class="mono ticket-no">{{ row.ticketNo }}</span>
      </template>
    </el-table-column>
    <el-table-column label="标题" prop="title" min-width="220" show-overflow-tooltip>
      <template #default="{ row }">
        <span class="ticket-title">{{ row.title }}</span>
      </template>
    </el-table-column>
    <el-table-column label="分类" prop="categoryName" width="120" />
    <el-table-column label="优先级" width="84" align="center">
      <template #default="{ row }">
        <PriorityTag :value="row.priority" />
      </template>
    </el-table-column>
    <el-table-column label="状态" width="112" align="center">
      <template #default="{ row }">
        <StatusTag :status="row.status" />
      </template>
    </el-table-column>
    <el-table-column v-if="mode === 'all'" label="提交人" prop="reporterName" width="110" />
    <el-table-column label="处理人" width="110">
      <template #default="{ row }">{{ row.assigneeName || '—' }}</template>
    </el-table-column>
    <el-table-column label="提交时间" width="150">
      <template #default="{ row }">{{ formatDateTime(row.submitTime) }}</template>
    </el-table-column>
    <template #empty>
      <el-empty description="暂无工单数据" :image-size="80" />
    </template>
  </el-table>
</template>