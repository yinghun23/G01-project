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
  const total = Number(overview.value?.totalTickets ?? 0)
  const max = Math.max(1, ...STATUS_OPTIONS.map((s) => Number(counts[s.value] ?? 0)))
  return STATUS_OPTIONS.map((s) => {
    const count = Number(counts[s.value] ?? 0)
    return {
      ...s,
      count,
      width: Math.round((count / max) * 100),
      share: total ? ((count / total) * 100).toFixed(1) : '0.0',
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
const adoptionTotal = computed(() => Number(adoption.value?.totalCount ?? 0))
const adoptedCount = computed(() => Number(adoption.value?.adoptedCount ?? 0))
const rejectedCount = computed(() => Number(adoption.value?.rejectedCount ?? 0))
const pendingCount = computed(() => Math.max(0, adoptionTotal.value - adoptedCount.value - rejectedCount.value))

const adoptionDonutStyle = computed(() => {
  if (!adoptionTotal.value) return { background: 'conic-gradient(#e8eef2 0 100%)' }
  const adoptedPct = Math.max(0, Math.min(100, (adoptedCount.value / adoptionTotal.value) * 100))
  const rejectedEnd = Math.max(adoptedPct, Math.min(100, adoptedPct + (rejectedCount.value / adoptionTotal.value) * 100))
  return {
    background: `conic-gradient(var(--c-success) 0 ${adoptedPct}%, var(--c-warning) ${adoptedPct}% ${rejectedEnd}%, #e8eef2 ${rejectedEnd}% 100%)`,
  }
})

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
  <div class="page stats-page">
    <section class="stats-hero" aria-labelledby="stats-title">
      <div class="hero-copy">
        <span class="hero-kicker"><el-icon><DataAnalysis /></el-icon> SERVICE INSIGHTS</span>
        <h1 id="stats-title" class="hero-title">统计看板</h1>
        <p class="hero-subtitle">概览 · 建议采纳率与驳回率 · 平均处理时长</p>
        <div class="hero-badges">
          <span class="hero-badge"><i class="badge-dot"></i>实时数据</span>
          <span class="hero-badge"><i class="badge-dot"></i>仅调度员可见</span>
        </div>
      </div>
      <div class="header-actions">
        <el-button :icon="Download" :loading="exporting" @click="exportStats">导出报表 CSV</el-button>
        <el-button type="primary" :icon="Refresh" @click="refreshAll">刷新数据</el-button>
      </div>
    </section>

    <!-- 概览：4 张指标卡 -->
    <div class="stat-grid" v-loading="loading.overview">
      <article class="stat-card tone-primary">
        <div class="stat-top">
          <span class="stat-label">总工单数</span>
          <span class="stat-icon"><el-icon><Tickets /></el-icon></span>
        </div>
        <div class="stat-value">{{ totalTickets }}<small>单</small></div>
        <div class="stat-sub"><i class="dot" />全部状态合计</div>
      </article>
      <article class="stat-card tone-success">
        <div class="stat-top">
          <span class="stat-label">今日新增</span>
          <span class="stat-icon"><el-icon><Calendar /></el-icon></span>
        </div>
        <div class="stat-value">{{ todayNew }}<small>单</small></div>
        <div class="stat-sub"><i class="dot" />今天提交的工单</div>
      </article>
      <article class="stat-card tone-danger">
        <div class="stat-top">
          <span class="stat-label">超时未关闭</span>
          <span class="stat-icon"><el-icon><Warning /></el-icon></span>
        </div>
        <div class="stat-value">{{ overdueCount }}<small>单</small></div>
        <div class="stat-sub"><i class="dot" />超过分类 SLA 小时数</div>
      </article>
      <article class="stat-card tone-purple">
        <div class="stat-top">
          <span class="stat-label">未关闭工单</span>
          <span class="stat-icon"><el-icon><Clock /></el-icon></span>
        </div>
        <div class="stat-value">{{ openCount }}<small>单</small></div>
        <div class="stat-sub"><i class="dot" />流转进行中的工单</div>
      </article>
    </div>

    <!-- 状态分布 -->
    <section class="panel" v-loading="loading.overview">
      <div class="section-heading">
        <span class="section-icon"><el-icon><DataAnalysis /></el-icon></span>
        <div>
          <h2 class="section-title">状态分布</h2>
          <p class="section-desc">点击任意状态卡片，查看对应的工单列表</p>
        </div>
      </div>

      <div class="status-grid">
        <button
          v-for="row in statusRows"
          :key="row.value"
          type="button"
          class="dist-card"
          :style="{ '--status-color': row.barColor }"
          @click="goStatus(row.value)"
        >
          <span class="dist-head">
            <StatusTag :status="row.value" />
            <span class="dist-share">{{ row.share }}%</span>
          </span>
          <span class="dist-number">{{ row.count }}</span>
          <span class="dist-progress">
            <span :style="{ width: row.width + '%', background: row.barColor }"></span>
          </span>
          <span class="dist-foot">查看对应工单 <span class="dist-arrow">→</span></span>
        </button>
      </div>
    </section>

    <!-- 采纳率 -->
    <section class="panel" v-loading="loading.adoption">
      <div class="panel-title-row">
        <div class="section-heading">
          <span class="section-icon"><el-icon><TrendCharts /></el-icon></span>
          <div>
            <h2 class="section-title">建议采纳率与驳回率</h2>
            <p class="section-desc">按时间范围查看 AI 建议的采纳情况</p>
          </div>
        </div>
        <div class="range-bar">
          <el-date-picker
            v-model="range"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            class="range-picker"
          />
          <el-button type="primary" @click="loadAdoption">查询</el-button>
          <el-button @click="resetRange">重置</el-button>
        </div>
      </div>

      <template v-if="adoption">
        <div class="adoption-overview">
          <div class="donut-card">
            <div class="donut" :style="adoptionDonutStyle">
              <div class="donut-inner">
                <strong>{{ formatPercent(adoption.adoptionRate) }}</strong>
                <span>建议采纳率</span>
              </div>
            </div>
            <ul class="donut-legend">
              <li><span class="legend-dot legend-adopted"></span><span>已采纳</span><b>{{ adoptedCount }}</b></li>
              <li><span class="legend-dot legend-rejected"></span><span>已驳回</span><b>{{ rejectedCount }}</b></li>
              <li><span class="legend-dot legend-pending"></span><span>待确认</span><b>{{ pendingCount }}</b></li>
            </ul>
          </div>

          <div class="stat-grid three adoption-stats">
            <article class="stat-card tone-primary">
              <div class="stat-top">
                <span class="stat-label">建议总数</span>
                <span class="stat-icon"><el-icon><DataAnalysis /></el-icon></span>
              </div>
              <div class="stat-value">{{ adoption.totalCount ?? 0 }}</div>
              <div class="stat-sub"><i class="dot" />含空建议占位行</div>
            </article>
            <article class="stat-card tone-success">
              <div class="stat-top">
                <span class="stat-label">采纳建议</span>
                <span class="stat-icon"><el-icon><CircleCheck /></el-icon></span>
              </div>
              <div class="stat-value">{{ adoption.adoptedCount ?? 0 }}</div>
              <div class="stat-sub"><i class="dot" />采纳率 {{ formatPercent(adoption.adoptionRate) }}</div>
            </article>
            <article class="stat-card tone-warning">
              <div class="stat-top">
                <span class="stat-label">驳回建议</span>
                <span class="stat-icon"><el-icon><CircleClose /></el-icon></span>
              </div>
              <div class="stat-value">{{ adoption.rejectedCount ?? 0 }}</div>
              <div class="stat-sub"><i class="dot" />驳回率 {{ formatPercent(adoption.rejectionRate) }}</div>
            </article>
          </div>
        </div>

        <div v-if="adoptionGroups.length" class="table-shell">
          <el-table :data="adoptionGroups" size="default" style="width: 100%" class="data-table">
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
        </div>
        <el-empty v-else description="该时间范围内暂无建议数据" :image-size="72" />
      </template>
      <el-empty v-else description="暂无采纳率数据" :image-size="72" />
    </section>

    <!-- 平均处理时长 -->
    <section class="panel duration-panel" v-loading="loading.duration">
      <div class="section-heading">
        <span class="section-icon"><el-icon><Timer /></el-icon></span>
        <div>
          <h2 class="section-title">平均处理时长</h2>
          <p class="section-desc">按已关闭工单统计，反映派单到完单的平均耗时</p>
        </div>
      </div>

      <template v-if="duration">
        <div class="stat-grid two duration-stats">
          <article class="stat-card tone-primary">
            <div class="stat-top">
              <span class="stat-label">已关闭工单数</span>
              <span class="stat-icon"><el-icon><CircleCheck /></el-icon></span>
            </div>
            <div class="stat-value">{{ duration.closedCount ?? 0 }}<small>单</small></div>
            <div class="stat-sub"><i class="dot" />仅统计已关闭工单</div>
          </article>
          <article class="stat-card tone-purple">
            <div class="stat-top">
              <span class="stat-label">平均处理时长</span>
              <span class="stat-icon"><el-icon><Timer /></el-icon></span>
            </div>
            <div class="stat-value text-value">{{ formatMinutes(duration.avgMinutes) }}</div>
            <div class="stat-sub"><i class="dot" />finish_time − assign_time 的均值</div>
          </article>
        </div>

        <div v-if="durationGroups.length" class="table-shell">
          <el-table :data="durationGroups" size="default" style="width: 100%" class="data-table">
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
        </div>
        <el-empty v-else description="暂无已关闭工单的处理时长数据" :image-size="72" />
      </template>
      <el-empty v-else description="暂无处理时长数据" :image-size="72" />
    </section>
  </div>
</template>

<style scoped>
.stats-page {
  --panel-radius: 16px;
}

.stats-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
  padding: 24px 28px;
  border: 1px solid rgba(0, 168, 160, 0.14);
  border-radius: 18px;
  overflow: hidden;
  background:
    radial-gradient(circle at 88% 18%, rgba(0, 168, 160, 0.15), transparent 30%),
    linear-gradient(120deg, #ffffff 0%, #f2fbfa 58%, #e5f7f5 100%);
  box-shadow: 0 10px 32px rgba(18, 86, 82, 0.06);
}

.stats-hero::after {
  content: '';
  position: absolute;
  right: -38px;
  bottom: -108px;
  width: 240px;
  height: 240px;
  border: 36px solid rgba(0, 168, 160, 0.06);
  border-radius: 50%;
  pointer-events: none;
}

.hero-copy {
  position: relative;
  z-index: 1;
  min-width: 260px;
}

.hero-kicker {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  line-height: 1;
  font-weight: 700;
  letter-spacing: 1.6px;
  color: var(--c-primary-deep);
}

.hero-kicker .el-icon {
  font-size: 15px;
}

.hero-title {
  margin: 9px 0 5px;
  font-size: 28px;
  line-height: 1.2;
  font-weight: 800;
  letter-spacing: 0.6px;
  color: #133f3e;
}

.hero-subtitle {
  margin: 0;
  font-size: 13.5px;
  color: var(--t-sub);
  letter-spacing: 0.2px;
}

.hero-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 13px;
}

.hero-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border: 1px solid rgba(0, 168, 160, 0.12);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.64);
  color: var(--t-sub);
  font-size: 12px;
}

.badge-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--c-primary);
  box-shadow: 0 0 0 3px rgba(0, 168, 160, 0.12);
}

.header-actions {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.stats-page > .panel {
  border-radius: var(--panel-radius);
  border-color: #e4edf0;
  padding: 20px 22px;
  box-shadow: 0 10px 28px rgba(19, 67, 70, 0.035);
}

.section-heading {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.section-heading > div {
  flex: 1;
  min-width: 0;
}

.section-icon {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 11px;
  color: var(--c-primary-deep);
  background: color-mix(in srgb, var(--c-primary) 10%, #ffffff);
}

.section-icon .el-icon {
  font-size: 18px;
}

.section-title {
  margin: 0;
  font-size: 16px;
  line-height: 1.3;
  font-weight: 700;
  color: var(--t-main);
  letter-spacing: 0.3px;
}

.section-desc {
  margin: 4px 0 0;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--t-dim);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stat-grid.three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.stat-grid.two {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.stat-card {
  --tone: var(--c-primary);
  position: relative;
  min-width: 0;
  overflow: hidden;
  padding: 18px 18px 16px;
  border: 1px solid color-mix(in srgb, var(--tone) 15%, var(--line));
  border-radius: 15px;
  background: linear-gradient(140deg, #ffffff 52%, color-mix(in srgb, var(--tone) 7%, #ffffff) 100%);
  box-shadow: 0 8px 24px rgba(19, 67, 70, 0.045);
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 26px rgba(19, 67, 70, 0.075);
}

.stat-card::after {
  content: '';
  position: absolute;
  width: 112px;
  height: 112px;
  right: -32px;
  top: -46px;
  border-radius: 50%;
  background: color-mix(in srgb, var(--tone) 7%, transparent);
  pointer-events: none;
}

.stat-card.tone-primary { --tone: var(--c-primary); }
.stat-card.tone-success { --tone: var(--c-success); }
.stat-card.tone-danger { --tone: var(--c-danger); }
.stat-card.tone-purple { --tone: var(--c-purple); }
.stat-card.tone-warning { --tone: var(--c-warning); }

.stat-top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.stat-label {
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.25px;
  color: var(--t-sub);
}

.stat-icon {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  border-radius: 11px;
  color: var(--tone);
  background: color-mix(in srgb, var(--tone) 11%, #ffffff);
}

.stat-icon .el-icon {
  font-size: 19px;
}

.stat-value {
  position: relative;
  z-index: 1;
  margin: 10px 0 8px;
  font-size: 32px;
  line-height: 1.15;
  font-weight: 800;
  letter-spacing: -0.6px;
  font-variant-numeric: tabular-nums;
  color: var(--tone);
  word-break: break-word;
}

.stat-value small {
  margin-left: 5px;
  font-size: 12px;
  font-weight: 500;
  letter-spacing: 0;
  color: var(--t-dim);
}

.stat-value.text-value {
  padding-top: 7px;
  font-size: 23px;
  letter-spacing: -0.2px;
}

.stat-sub {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--t-dim);
}

.stat-sub .dot {
  width: 5px;
  height: 5px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--tone);
}

.status-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(152px, 1fr));
  gap: 12px;
  margin-top: 16px;
}

.dist-card {
  --status-color: var(--c-primary);
  display: flex;
  flex-direction: column;
  gap: 9px;
  min-width: 0;
  padding: 14px 15px 12px;
  border: 1px solid color-mix(in srgb, var(--status-color) 16%, var(--line));
  border-radius: 14px;
  font: inherit;
  color: inherit;
  text-align: left;
  cursor: pointer;
  background: linear-gradient(155deg, #ffffff 36%, color-mix(in srgb, var(--status-color) 8%, #ffffff) 100%);
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.dist-card:hover {
  transform: translateY(-2px);
  border-color: color-mix(in srgb, var(--status-color) 36%, var(--line));
  box-shadow: 0 10px 22px color-mix(in srgb, var(--status-color) 12%, transparent);
}

.dist-card:focus-visible {
  outline: 2px solid color-mix(in srgb, var(--status-color) 55%, transparent);
  outline-offset: 2px;
}

.dist-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.dist-share {
  font-size: 11.5px;
  color: var(--t-dim);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.dist-number {
  font-size: 30px;
  font-weight: 800;
  line-height: 1.05;
  letter-spacing: -0.6px;
  color: var(--t-main);
  font-variant-numeric: tabular-nums;
}

.dist-progress {
  display: block;
  height: 7px;
  overflow: hidden;
  border-radius: 999px;
  background: color-mix(in srgb, var(--status-color) 11%, #eef4f6);
}

.dist-progress > span {
  display: block;
  height: 100%;
  border-radius: inherit;
  transition: width 0.4s ease;
}

.dist-foot {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 1px;
  font-size: 12px;
  color: var(--t-dim);
}

.dist-arrow {
  color: var(--status-color);
  font-weight: 700;
  transition: transform 0.2s ease;
}

.dist-card:hover .dist-arrow {
  transform: translateX(3px);
}

.panel-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.adoption-overview {
  display: grid;
  grid-template-columns: 282px minmax(0, 1fr);
  align-items: stretch;
  gap: 18px;
  margin-bottom: 18px;
}

.donut-card {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 17px;
  min-width: 0;
  padding: 14px 16px;
  border: 1px solid var(--line);
  border-radius: 15px;
  background: linear-gradient(140deg, #f9fdfc 0%, #f2faf8 100%);
}

.donut {
  width: 122px;
  height: 122px;
  flex-shrink: 0;
  padding: 14px;
  border-radius: 50%;
  box-shadow: 0 7px 18px rgba(21, 89, 82, 0.09);
}

.donut-inner {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  border-radius: 50%;
  background: #ffffff;
}

.donut-inner strong {
  font-size: 21px;
  line-height: 1.1;
  font-weight: 800;
  letter-spacing: -0.6px;
  color: var(--c-primary-deep);
  font-variant-numeric: tabular-nums;
}

.donut-inner span {
  margin-top: 5px;
  font-size: 11px;
  color: var(--t-dim);
  white-space: nowrap;
}

.donut-legend {
  display: flex;
  flex-direction: column;
  gap: 9px;
  min-width: 70px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.donut-legend li {
  display: grid;
  grid-template-columns: 8px 1fr auto;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--t-sub);
  white-space: nowrap;
}

.donut-legend b {
  margin-left: 4px;
  font-size: 14px;
  color: var(--t-main);
  font-variant-numeric: tabular-nums;
  text-align: right;
}

.legend-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.legend-adopted { background: var(--c-success); }
.legend-rejected { background: var(--c-warning); }
.legend-pending { background: #cddae1; }

.adoption-stats {
  margin: 0;
}

.adoption-stats .stat-card {
  padding: 15px 16px 14px;
}

.adoption-stats .stat-value {
  font-size: 28px;
}

.range-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.range-bar :deep(.el-date-editor.el-input__wrapper),
.range-bar :deep(.el-date-editor) {
  width: 315px;
  max-width: 100%;
}

.table-shell {
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.table-shell :deep(.el-table) {
  --el-table-header-bg-color: #f6fbfb;
  --el-table-row-hover-bg-color: #f3faf9;
  --el-table-border-color: #edf3f5;
}

.table-shell :deep(.el-table th.el-table__cell) {
  font-weight: 600;
  color: var(--t-sub);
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
  flex-shrink: 0;
  text-align: right;
  font-size: 12.5px;
  color: var(--t-sub);
  font-variant-numeric: tabular-nums;
}

.duration-stats {
  margin: 16px 0 18px;
}

.duration-text {
  font-weight: 600;
  color: var(--t-main);
}

@media (max-width: 1120px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .adoption-overview {
    grid-template-columns: 1fr;
  }

  .donut-card {
    justify-content: center;
  }
}

@media (max-width: 900px) {
  .stat-grid.three,
  .stat-grid.two {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 680px) {
  .stats-hero {
    padding: 20px;
  }

  .stat-grid,
  .stat-grid.three,
  .stat-grid.two {
    grid-template-columns: 1fr;
  }

  .donut-card {
    flex-direction: column;
  }

  .donut-legend {
    width: 150px;
  }

  .header-actions {
    width: 100%;
  }
}
</style>
