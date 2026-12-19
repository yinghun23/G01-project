<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Calendar,
  CircleCheck,
  CircleClose,
  Clock,
  DataAnalysis,
  Download,
  Refresh,
  Tickets,
  Timer,
  TrendCharts,
  Warning,
} from '@element-plus/icons-vue'
import { getAdoption, getDuration, getOverview } from '@/api/stats'
import { downloadCsv, exportStatsCsv } from '@/api/users'
import { ElMessage } from 'element-plus'
import { STATUS_OPTIONS } from '@/constants/dict'
import { formatMinutes, formatPercent } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const router = useRouter()

const loading = reactive({ overview: false, adoption: false, duration: false })
const overview = ref(null)
const adoption = ref(null)
const duration = ref(null)
const range = ref(null)
const exporting = ref(false)

async function exportStats() {
  exporting.value = true
  try {
    const params = {}
    if (Array.isArray(range.value) && range.value.length === 2) {
      params.startTime = range.value[0]
      params.endTime = range.value[1]
    }
    const blob = await exportStatsCsv(params)
    downloadCsv(blob, `统计看板报表_${new Date().toISOString().slice(0, 10)}.csv`)
    ElMessage.success('统计报表已导出（Excel 可直接打开）')
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    exporting.value = false
  }
}

async function loadOverview() {
  loading.overview = true
  try {
    overview.value = await getOverview()
  } catch (e) {
    overview.value = null
  } finally {
    loading.overview = false
  }
}

async function loadAdoption() {
  loading.adoption = true
  try {
    const params = {}
    if (Array.isArray(range.value) && range.value.length === 2) {
      params.startTime = range.value[0]
      params.endTime = range.value[1]
    }
    adoption.value = await getAdoption(params)
  } catch (e) {
    adoption.value = null
  } finally {
    loading.adoption = false
  }
}

async function loadDuration() {
  loading.duration = true
  try {
    duration.value = await getDuration()
  } catch (e) {
    duration.value = null
  } finally {
    loading.duration = false
  }
}

function refreshAll() {
  loadOverview()
  loadAdoption()
  loadDuration()
}

function resetRange() {
  range.value = null
  loadAdoption()
}

const STATUS_BAR_COLOR = {
  SUBMITTED: '#93a1ae',
  AI_SUGGESTED: '#e09a3c',
  ASSIGNED: '#5b8def',
  PROCESSING: '#6b7fd7',
  CLOSED: '#4fa96a',
}

const statusRows = computed(() => {
  const counts = overview.value?.statusCounts || {}
  const max = Math.max(1, ...STATUS_OPTIONS.map((s) => Number(counts[s.value] ?? 0)))
  return STATUS_OPTIONS.map((s) => {
    const count = Number(counts[s.value] ?? 0)
    return {
      ...s,
      count,
      width: Math.round((count / max) * 100),
      barColor: STATUS_BAR_COLOR[s.value] || '#00a8a0',
    }
  })
})

const totalTickets = computed(() => Number(overview.value?.totalTickets ?? 0))
const todayNew = computed(() => Number(overview.value?.todayNew ?? 0))
const overdueCount = computed(() => Number(overview.value?.overdueCount ?? 0))
const closedCount = computed(() => statusRows.value.find((s) => s.value === 'CLOSED')?.count ?? 0)
const openCount = computed(() => Math.max(0, totalTickets.value - closedCount.value))

const adoptionGroups = computed(() => adoption.value?.groups || [])
const durationGroups = computed(() => duration.value?.groups || [])

function goStatus(status) {
  router.push({ path: '/dispatcher/tickets', query: { status } })
}

function barPercent(value) {
  const n = Number(value)
  if (!Number.isFinite(n)) return 0
  return Math.max(0, Math.min(100, Math.round(n)))
}

onMounted(refreshAll)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">统计看板</h1>
        <p class="page-subtitle">概览 · 建议采纳率与驳回率 · 平均处理时长（仅调度员可访问）</p>
      </div>
      <div class="header-actions">
        <el-button :icon="Download" :loading="exporting" @click="exportStats">导出报表 CSV</el-button>
        <el-button :icon="Refresh" @click="refreshAll">刷新数据</el-button>
      </div>
    </div>

    <!-- 概览：4 张指标卡 -->
    <div class="stat-grid" v-loading="loading.overview">
      <div class="stat-card tone-primary">
        <div class="stat-top">
          <span>总工单数</span>
          <i class="stat-icon"><el-icon><Tickets /></el-icon></i>
        </div>
        <div class="stat-value">{{ totalTickets }}</div>
        <div class="stat-sub"><i class="dot" />全部状态合计</div>
      </div>
      <div class="stat-card tone-success">
        <div class="stat-top">
          <span>今日新增</span>
          <i class="stat-icon"><el-icon><Calendar /></el-icon></i>
        </div>
        <div class="stat-value">{{ todayNew }}</div>
        <div class="stat-sub"><i class="dot" />今天提交的工单</div>
      </div>
      <div class="stat-card tone-danger">
        <div class="stat-top">
          <span>超时未关闭</span>
          <i class="stat-icon"><el-icon><Warning /></el-icon></i>
        </div>
        <div class="stat-value">{{ overdueCount }}</div>
        <div class="stat-sub"><i class="dot" />超过分类 SLA 小时数</div>
      </div>
      <div class="stat-card tone-purple">
        <div class="stat-top">
          <span>未关闭工单</span>
          <i class="stat-icon"><el-icon><Clock /></el-icon></i>
        </div>
        <div class="stat-value">{{ openCount }}</div>
        <div class="stat-sub"><i class="dot" />流转进行中的工单</div>
      </div>
    </div>

    <!-- 状态分布 -->
    <div class="panel" v-loading="loading.overview">
      <div class="card-title">
        <el-icon><DataAnalysis /></el-icon>
        <span>状态分布</span>
        <span class="title-note">点击任意状态可跳转到对应工单列表</span>
      </div>

      <div class="status-dist">
        <div v-for="row in statusRows" :key="row.value" class="dist-row" @click="goStatus(row.value)">
          <div class="dist-label"><StatusTag :status="row.value" /></div>
          <div class="dist-bar">
            <div class="dist-fill" :style="{ width: row.width + '%', background: row.barColor }" />
          </div>
          <div class="dist-count">{{ row.count }}</div>
        </div>
      </div>
    </div>

    <!-- 采纳率 -->
    <div class="panel" v-loading="loading.adoption">
      <div class="panel-title-row">
        <div class="card-title no-mb">
          <el-icon><TrendCharts /></el-icon>
          <span>建议采纳率与驳回率</span>
        </div>
        <div class="range-bar">
          <el-date-picker
            v-model="range"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 340px"
          />
          <el-button type="primary" @click="loadAdoption">查询</el-button>
          <el-button @click="resetRange">重置</el-button>
        </div>
      </div>

      <template v-if="adoption">
        <div class="stat-grid three">
          <div class="stat-card tone-primary">
            <div class="stat-top">
              <span>建议总数</span>
              <i class="stat-icon"><el-icon><DataAnalysis /></el-icon></i>
            </div>
            <div class="stat-value">{{ adoption.totalCount ?? 0 }}</div>
            <div class="stat-sub"><i class="dot" />含空建议占位行</div>
          </div>
          <div class="stat-card tone-success">
            <div class="stat-top">
              <span>采纳建议</span>
              <i class="stat-icon"><el-icon><CircleCheck /></el-icon></i>
            </div>
            <div class="stat-value">{{ adoption.adoptedCount ?? 0 }}</div>
            <div class="stat-sub"><i class="dot" />采纳率 {{ formatPercent(adoption.adoptionRate) }}</div>
          </div>
          <div class="stat-card tone-warning">
            <div class="stat-top">
              <span>驳回建议</span>
              <i class="stat-icon"><el-icon><CircleClose /></el-icon></i>
            </div>
            <div class="stat-value">{{ adoption.rejectedCount ?? 0 }}</div>
            <div class="stat-sub"><i class="dot" />驳回率 {{ formatPercent(adoption.rejectionRate) }}</div>
          </div>
        </div>

        <el-table v-if="adoptionGroups.length" :data="adoptionGroups" size="default" style="width: 100%">
          <el-table-column label="建议分类" prop="categoryName" min-width="140">
            <template #default="{ row }">{{ row.categoryName || '—' }}</template>
          </el-table-column>
          <el-table-column label="建议总数" prop="totalCount" width="100" align="center" />
          <el-table-column label="采纳数" prop="adoptedCount" width="90" align="center" />
          <el-table-column label="采纳率" min-width="180">
            <template #default="{ row }">
              <div class="rate-cell">
                <el-progress
                  :percentage="barPercent(row.adoptionRate)"
                  :show-text="false"
                  :stroke-width="8"
                  color="#4fa96a"
                  class="rate-bar"
                />
                <span class="rate-text">{{ formatPercent(row.adoptionRate) }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="驳回数" prop="rejectedCount" width="90" align="center" />
          <el-table-column label="驳回率" min-width="180">
            <template #default="{ row }">
              <div class="rate-cell">
                <el-progress
                  :percentage="barPercent(row.rejectionRate)"
                  :show-text="false"
                  :stroke-width="8"
                  color="#e09a3c"
                  class="rate-bar"
                />
                <span class="rate-text">{{ formatPercent(row.rejectionRate) }}</span>
              </div>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else description="该时间范围内暂无建议数据" :image-size="72" />
      </template>
      <el-empty v-else description="暂无采纳率数据" :image-size="72" />
    </div>

    <!-- 平均处理时长 -->
    <div class="panel" v-loading="loading.duration">
      <div class="card-title">
        <el-icon><Timer /></el-icon>
        <span>平均处理时长</span>
      </div>

      <template v-if="duration">
        <div class="stat-grid two">
          <div class="stat-card tone-primary">
            <div class="stat-top">
              <span>已关闭工单数</span>
              <i class="stat-icon"><el-icon><CircleCheck /></el-icon></i>
            </div>
            <div class="stat-value">{{ duration.closedCount ?? 0 }}</div>
            <div class="stat-sub"><i class="dot" />仅统计已关闭工单</div>
          </div>
          <div class="stat-card tone-purple">
            <div class="stat-top">
              <span>平均处理时长</span>
              <i class="stat-icon"><el-icon><Timer /></el-icon></i>
            </div>
            <div class="stat-value">{{ formatMinutes(duration.avgMinutes) }}</div>
            <div class="stat-sub"><i class="dot" />finish_time − assign_time 的均值</div>
          </div>
        </div>

        <el-table v-if="durationGroups.length" :data="durationGroups" size="default" style="width: 100%">
          <el-table-column label="分类" prop="categoryName" min-width="160">
            <template #default="{ row }">{{ row.categoryName || '—' }}</template>
          </el-table-column>
          <el-table-column label="已关闭工单数" prop="closedCount" width="140" align="center" />
          <el-table-column label="平均处理时长" min-width="180">
            <template #default="{ row }">
              <span class="duration-text">{{ formatMinutes(row.avgMinutes) }}</span>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else description="暂无已关闭工单的处理时长数据" :image-size="72" />
      </template>
      <el-empty v-else description="暂无处理时长数据" :image-size="72" />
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

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stat-grid.three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin-bottom: 18px;
}

.stat-grid.two {
  grid-template-columns: repeat(2, minmax(0, 1fr));
  margin-bottom: 18px;
}

.stat-card {
  --tone: var(--c-primary);
  position: relative;
  padding: 16px 18px 15px 22px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid var(--line);
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.03);
  overflow: hidden;
}

.stat-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  background: var(--tone);
}

.stat-card.tone-primary { --tone: var(--c-primary); }
.stat-card.tone-success { --tone: var(--c-success); }
.stat-card.tone-danger { --tone: var(--c-danger); }
.stat-card.tone-purple { --tone: var(--c-purple); }
.stat-card.tone-warning { --tone: var(--c-warning); }

.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 13.5px;
  color: var(--t-sub);
}

.stat-icon {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  font-style: normal;
  font-size: 17px;
  color: var(--tone);
  background: color-mix(in srgb, var(--tone) 11%, #ffffff);
}

.stat-value {
  margin: 6px 0 6px;
  font-size: 30px;
  font-weight: 800;
  color: var(--tone);
  line-height: 1.15;
  font-variant-numeric: tabular-nums;
  word-break: break-all;
}

.stat-sub {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--t-dim);
}

.stat-sub .dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--tone);
  flex-shrink: 0;
}

.card-title .title-note {
  margin-left: 6px;
  font-size: 12px;
  font-weight: 400;
  color: var(--t-dim);
}

.card-title.no-mb {
  margin-bottom: 0;
}

.status-dist {
  padding-top: 2px;
}

.dist-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 7px 10px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.15s;
}

.dist-row:hover {
  background: var(--bg-hover);
}

.dist-label {
  width: 96px;
  flex-shrink: 0;
}

.dist-bar {
  flex: 1;
  height: 12px;
  border-radius: 999px;
  background: #f1f5f7;
  overflow: hidden;
}

.dist-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.4s ease;
}

.dist-count {
  width: 44px;
  text-align: right;
  font-weight: 700;
  color: var(--t-main);
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}

.range-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.rate-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.rate-bar {
  flex: 1;
  min-width: 60px;
}

.rate-text {
  width: 58px;
  text-align: right;
  font-size: 12.5px;
  color: var(--t-sub);
  font-variant-numeric: tabular-nums;
}

.duration-text {
  font-weight: 600;
  color: var(--t-main);
}

@media (max-width: 1100px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .stat-grid.three,
  .stat-grid.two {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>