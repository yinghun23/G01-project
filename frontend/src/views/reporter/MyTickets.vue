<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { getMyTickets } from '@/api/tickets'
import { STATUS_OPTIONS } from '@/constants/dict'
import TicketTable from '@/components/TicketTable.vue'

const router = useRouter()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const filters = reactive({
  status: '',
  keyword: '',
  timeRange: null,
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 10,
})

function buildParams() {
  const params = { pageNum: pagination.pageNum, pageSize: pagination.pageSize }
  if (filters.status) params.status = filters.status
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

function handleReset() {
  filters.status = ''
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
        <h1 class="page-title">我的工单</h1>
        <p class="page-subtitle">仅显示本人提交的工单，可查看完整详情；浏览全部工单请用左侧「全部工单」</p>
      </div>
      <div class="header-actions">
        <el-button type="primary" :icon="Plus" @click="router.push('/reporter/submit')">提交新工单</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="filter-bar">
        <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 150px">
          <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>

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
.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.table-wrap {
  margin-top: 16px;
}
</style>