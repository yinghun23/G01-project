<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh, Search } from '@element-plus/icons-vue'
import { getTickets } from '@/api/tickets'
import { STATUS_OPTIONS } from '@/constants/dict'
import { useAuthStore } from '@/stores/auth'
import TicketTable from '@/components/TicketTable.vue'

const router = useRouter()
const auth = useAuthStore()

const subtitle = computed(() =>
  auth.role === 'ENGINEER'
    ? '可浏览全部工单的简略信息；只有派给你的工单能查看完整详情并接单处理'
    : '可浏览全部工单的简略信息；只有本人提交的工单能查看完整详情'
)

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
    const data = await getTickets(buildParams())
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
  router.push({ path: `/tickets/${row.id}`, query: { from: 'all' } })
}

onMounted(fetchList)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">全部工单</h1>
        <p class="page-subtitle">{{ subtitle }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="filter-bar">
        <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 150px" @change="handleSearch">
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
        <TicketTable :list="list" :loading="loading" mode="all" @row-click="handleRowClick" />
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
.table-wrap {
  margin-top: 16px;
}
</style>
