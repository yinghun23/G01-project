<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Download, Refresh, Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getTickets } from '@/api/tickets'
import { downloadCsv, exportTicketsCsv } from '@/api/users'
import { getCategories } from '@/api/master'
import { getOverview } from '@/api/stats'
import { PRIORITY_OPTIONS, STATUS_META, STATUS_OPTIONS } from '@/constants/dict'
import StatusTag from '@/components/StatusTag.vue'
import TicketTable from '@/components/TicketTable.vue'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const categories = ref([])
const overview = ref(null)

const filters = reactive({
  status: '',
  categoryId: null,
  priority: null,
  keyword: '',
  timeRange: null,
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 10,
})

const statusChips = computed(() =>
  STATUS_OPTIONS.map((s) => ({
    ...s,
    count: Number(overview.value?.statusCounts?.[s.value] ?? 0),
  }))
)

const totalTickets = computed(() => Number(overview.value?.totalTickets ?? 0))

const exporting = ref(false)

async function exportTickets() {
  exporting.value = true
  try {
    const { pageNum, pageSize, ...filtersOnly } = buildParams()
    const blob = await exportTicketsCsv(filtersOnly)
    downloadCsv(blob, `工单明细报表_${new Date().toISOString().slice(0, 10)}.csv`)
    ElMessage.success('工单明细已导出（Excel 可直接打开）')
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    exporting.value = false
  }
}

function buildParams() {
  const params = { pageNum: pagination.pageNum, pageSize: pagination.pageSize }
  if (filters.status) params.status = filters.status
  if (filters.categoryId) params.categoryId = filters.categoryId
  if (filters.priority) params.priority = filters.priority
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

async function loadAux() {
  try {
    const data = await getCategories({ pageNum: 1, pageSize: 50, enabled: 1 })
    categories.value = data?.list || []
  } catch (e) {
    categories.value = []
  }
  try {
    overview.value = await getOverview()
  } catch (e) {
    overview.value = null
  }
}

function handleSearch() {
  pagination.pageNum = 1
  fetchList()
}

function handleReset() {
  filters.status = ''
  filters.categoryId = null
  filters.priority = null
  filters.keyword = ''
  filters.timeRange = null
  pagination.pageNum = 1
  fetchList()
}

function handleSizeChange() {
  pagination.pageNum = 1
  fetchList()
}

function pickStatus(status) {
  filters.status = status
  handleSearch()
}

function handleRowClick(row) {
  router.push(`/tickets/${row.id}`)
}

function syncStatusFromQuery() {
  const q = typeof route.query.status === 'string' ? route.query.status : ''
  filters.status = q && STATUS_META[q] ? q : ''
}

onMounted(() => {
  syncStatusFromQuery()
  fetchList()
  loadAux()
})

// 同一个组件实例内 query 变化（如看板点状态跳转后再点侧栏「工单调度」清掉 query）时同步筛选并重新拉取
watch(
  () => route.query.status,
  () => {
    syncStatusFromQuery()
    pagination.pageNum = 1
    fetchList()
  }
)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">工单调度</h1>
        <p class="page-subtitle">全量工单 · 多条件分页查询；点击行进入详情进行采纳/驳回/派单</p>
      </div>
      <div class="header-actions">
        <el-button :icon="Download" :loading="exporting" @click="exportTickets">导出 CSV</el-button>
        <el-button :icon="Refresh" @click="handleReset">刷新重置</el-button>
      </div>
    </div>

    <div v-if="overview" class="status-chips">
      <button
        type="button"
        class="chip"
        :class="{ active: !filters.status }"
        @click="pickStatus('')"
      >
        <span class="chip-label">全部</span>
        <span class="chip-count">{{ totalTickets }}</span>
      </button>
      <button
        v-for="s in statusChips"
        :key="s.value"
        type="button"
        class="chip"
        :class="{ active: filters.status === s.value }"
        @click="pickStatus(s.value)"
      >
        <StatusTag :status="s.value" />
        <span class="chip-count">{{ s.count }}</span>
      </button>
    </div>

    <div class="panel">
      <div class="filter-bar">
        <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 140px">
          <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>

        <el-select
          v-model="filters.categoryId"
          placeholder="全部分类"
          clearable
          filterable
          style="width: 150px"
        >
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>

        <el-select v-model="filters.priority" placeholder="全部优先级" clearable style="width: 130px">
          <el-option v-for="p in PRIORITY_OPTIONS" :key="p.value" :label="p.label" :value="p.value" />
        </el-select>

        <el-input
          v-model="filters.keyword"
          placeholder="工单号 / 标题关键字"
          clearable
          style="width: 210px"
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
.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.status-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid var(--line-strong);
  background: #fff;
  cursor: pointer;
  font-family: inherit;
  font-size: 13px;
  color: var(--t-main);
  transition: all 0.15s;
}

.chip:hover {
  border-color: color-mix(in srgb, var(--c-primary) 45%, #ffffff);
}

.chip.active {
  border-color: var(--c-primary);
  box-shadow: 0 0 0 2px color-mix(in srgb, var(--c-primary) 16%, #ffffff);
  background: color-mix(in srgb, var(--c-primary) 7%, #ffffff);
}

.chip-label {
  font-weight: 600;
}

.chip-count {
  min-width: 22px;
  padding: 0 6px;
  border-radius: 999px;
  background: #eef2f5;
  color: var(--t-sub);
  font-size: 12px;
  font-weight: 700;
  line-height: 20px;
  text-align: center;
}

.chip.active .chip-count {
  background: var(--c-primary);
  color: #fff;
}

.table-wrap {
  margin-top: 16px;
}
</style>