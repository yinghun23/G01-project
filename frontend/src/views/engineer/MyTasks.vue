<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh, Search } from '@element-plus/icons-vue'
import { getMyTickets } from '@/api/tickets'
import TicketTable from '@/components/TicketTable.vue'

const router = useRouter()

const activeTab = ref('ALL')
const loading = ref(false)
const list = ref([])
const total = ref(0)

const filters = reactive({
  keyword: '',
  timeRange: null,
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 10,
})

function buildParams() {
  const params = { pageNum: pagination.pageNum, pageSize: pagination.pageSize }
  if (activeTab.value !== 'ALL') params.status = activeTab.value
  if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
  if (Array.isArray(filters.timeRange) && filters.timeRange.length === 2) {
    params.startTime = filters.timeRange[0]
    params.endTime = filters.timeRange[1]
  }
  return params
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getMyTickets(buildParams())
    list.value = data?.list || []
    total.value = Number(data?.total || 0)
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pagination.pageNum = 1
  fetchList()
}

function handleTabChange() {
  handleSearch()
}

function handleReset() {
  filters.keyword = ''
  filters.timeRange = null
  pagination.pageNum = 1
  fetchList()
}

function handleSizeChange() {
  pagination.pageNum = 1
  fetchList()
}

function handleRowClick(row) {
  router.push(`/tickets/${row.id}`)
}

onMounted(fetchList)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的任务</h1>
        <p class="page-subtitle">只显示派给你的工单：待接单 → 接单 → 提交处理结果，等待提交人或调度员验收</p>
      </div>
    </div>

    <div class="panel">
      <el-tabs v-model="activeTab" class="status-tabs" @tab-change="handleTabChange">
        <el-tab-pane label="全部" name="ALL" />
        <el-tab-pane label="待接单" name="ASSIGNED" />
        <el-tab-pane label="处理中" name="PROCESSING" />
        <el-tab-pane label="已关闭" name="CLOSED" />
      </el-tabs>

      <div class="filter-bar">
        <el-input
          v-model="filters.keyword"
          placeholder="工单号 / 标题关键字"
          clearable
          style="width: 220px"
          :prefix-icon="Search"
          @keyup.enter="handleSearch"
        />

        <el-date-picker
          v-model="filters.timeRange"
          type="datetimerange"
          range-separator="至"
          start-placeholder="提交时间起"
          end-placeholder="提交时间止"
          value-format="YYYY-MM-DD HH:mm:ss"
          style="width: 360px"
        />

        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>

      <div class="table-wrap">
        <TicketTable :list="list" :loading="loading" mode="mine" @row-click="handleRowClick" />
      </div>

      <div class="pager">
        <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="handleSizeChange"
          @current-change="fetchList"
        />
      </div>
    </div>
  </div>
</template>

<style scoped>
.status-tabs {
  margin-bottom: 4px;
}

.status-tabs :deep(.el-tabs__header) {
  margin-bottom: 14px;
}

.table-wrap {
  margin-top: 16px;
}
</style>