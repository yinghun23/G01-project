<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  Briefcase,
  CircleCheck,
  Clock,
  Medal,
  Refresh,
  StarFilled,
  Tickets,
  TrendCharts,
  User,
} from '@element-plus/icons-vue'
import { getMyProfile } from '@/api/master'
import { SKILL_LEVEL_META } from '@/constants/dict'
import { formatDateTimeFull, formatScore } from '@/utils/format'

const loading = ref(false)
const profile = ref(null)
const engineer = computed(() => profile.value?.engineer || {})
const levelMeta = computed(() => SKILL_LEVEL_META[engineer.value.skillLevel] || SKILL_LEVEL_META.JUNIOR)
const skills = computed(() =>
  (engineer.value.skills || '').split(',').map((s) => s.trim()).filter(Boolean)
)
const assessments = computed(() => profile.value?.assessments || [])
const scorePercent = computed(() => {
  const value = (Number(engineer.value.assessmentScore ?? 3) / 5) * 100
  return Math.max(0, Math.min(100, Math.round(Number.isFinite(value) ? value : 0)))
})
const completionRate = computed(() => {
  const total = Number(profile.value?.totalTickets ?? 0)
  const finished = Number(profile.value?.finishedTickets ?? 0)
  return total > 0 ? Math.max(0, Math.min(100, Math.round((finished / total) * 100))) : 0
})

async function fetchProfile() {
  loading.value = true
  try {
    profile.value = await getMyProfile()
  } catch (e) {
    profile.value = null
  } finally {
    loading.value = false
  }
}

onMounted(fetchProfile)
</script>

<template>
  <div class="page profile-page" v-loading="loading">
    <div class="page-header">
      <div>
        <span class="eyebrow">ENGINEER PROFILE</span>
        <h1 class="page-title">我的能力档案</h1>
        <p class="page-subtitle">能力等级、工作经验与调度员评价由调度员维护；评价分会参与 AI 分派打分</p>
      </div>
      <el-button :icon="Refresh" @click="fetchProfile">刷新</el-button>
    </div>

    <template v-if="engineer.id">
      <!-- 身份与能力评分头图 -->
      <section class="profile-hero">
        <div class="hero-identity">
          <div class="avatar-wrap">
            <span class="avatar-lg">{{ (engineer.name || '我').slice(0, 1) }}</span>
          </div>
          <div class="identity-text">
            <div class="name-row">
              <span class="name">{{ engineer.name }}</span>
              <span class="level-badge" :style="{ color: levelMeta.color }">{{ levelMeta.label }}工程师</span>
              <span class="duty-pill" :class="{ 'is-off': engineer.onDuty !== 1 }">
                <i class="duty-dot"></i>{{ engineer.onDuty === 1 ? '在岗' : '离岗' }}
              </span>
            </div>
            <p class="hero-caption">{{ engineer.groupName || '未分组' }} · 从业 {{ engineer.experienceYears ?? 0 }} 年</p>
            <div class="hero-meta">
              <span><el-icon><Briefcase /></el-icon>{{ engineer.groupName || '未分组' }}</span>
              <i class="meta-sep"></i>
              <span><el-icon><User /></el-icon>从业 {{ engineer.experienceYears ?? 0 }} 年</span>
              <i class="meta-sep"></i>
              <span><el-icon><Clock /></el-icon>当前负载 <b>{{ engineer.currentLoad ?? 0 }}/{{ engineer.capacity ?? 0 }}</b></span>
            </div>
          </div>
        </div>

        <div class="score-box">
          <div class="score-top">
            <span class="score-label">调度员能力评价</span>
            <span class="weight-tag">AI 权重 20%</span>
          </div>
          <div class="score-line">
            <strong>{{ formatScore(engineer.assessmentScore) }}</strong><span>/ 5.00</span>
          </div>
          <div class="score-progress"><span :style="{ width: scorePercent + '%' }"></span></div>
          <div class="score-foot">评价分会参与 AI 候选工程师打分</div>
        </div>
      </section>

      <div class="profile-grid">
        <section class="panel workload-panel">
          <div class="section-heading">
            <span class="section-icon"><el-icon><TrendCharts /></el-icon></span>
            <div>
              <h2 class="section-title">工作量统计</h2>
              <p class="section-desc">从累计接单到验收完成的整体表现</p>
            </div>
          </div>

          <div class="metric-grid">
            <div class="metric-card tone-primary">
              <span class="metric-icon"><el-icon><Tickets /></el-icon></span>
              <div>
                <div class="metric-value">{{ profile.totalTickets ?? 0 }}</div>
                <div class="metric-label">累计接单</div>
              </div>
            </div>
            <div class="metric-card tone-success">
              <span class="metric-icon"><el-icon><CircleCheck /></el-icon></span>
              <div>
                <div class="metric-value">{{ profile.finishedTickets ?? 0 }}</div>
                <div class="metric-label">已完成</div>
              </div>
            </div>
            <div class="metric-card tone-warning">
              <span class="metric-icon"><el-icon><Clock /></el-icon></span>
              <div>
                <div class="metric-value">{{ profile.processingTickets ?? 0 }}</div>
                <div class="metric-label">进行中</div>
              </div>
            </div>
            <div class="metric-card tone-purple">
              <span class="metric-icon"><el-icon><StarFilled /></el-icon></span>
              <div>
                <div class="metric-value">{{ formatScore(engineer.avgScore) }}</div>
                <div class="metric-label">历史验收评分</div>
              </div>
            </div>
          </div>

          <div class="completion">
            <div class="completion-head">
              <span>完成进度</span>
              <span><b>{{ profile.finishedTickets ?? 0 }}</b> / {{ profile.totalTickets ?? 0 }} 单</span>
            </div>
            <div class="completion-track"><span :style="{ width: completionRate + '%' }"></span></div>
          </div>
        </section>

        <section class="panel skill-panel">
          <div class="section-heading">
            <span class="section-icon"><el-icon><Briefcase /></el-icon></span>
            <div>
              <h2 class="section-title">技能与经验</h2>
              <p class="section-desc">专业方向与调度员的综合评价</p>
            </div>
          </div>

          <div class="info-label">技能编码</div>
          <div class="skill-tags">
            <span v-for="s in skills" :key="s" class="skill-chip">{{ s }}</span>
            <span v-if="!skills.length" class="muted">暂未登记技能</span>
          </div>

          <div class="info-label">工作经验</div>
          <div class="info-pills">
            <span class="info-pill">从业 {{ engineer.experienceYears ?? 0 }} 年</span>
            <span class="info-pill">{{ levelMeta.label }}工程师</span>
            <span class="info-pill">{{ engineer.groupName || '未分组' }}</span>
          </div>

          <div class="eval-block">
            <div class="info-label">调度员评语</div>
            <div class="evaluation">{{ engineer.evaluation || '暂无评语' }}</div>
          </div>

          <div class="assess-time">最近评估：{{ formatDateTimeFull(engineer.assessmentTime) }}</div>
        </section>
      </div>

      <section class="panel timeline-panel">
        <div class="section-heading">
          <span class="section-icon"><el-icon><Medal /></el-icon></span>
          <div>
            <h2 class="section-title">能力评估记录</h2>
            <p class="section-desc">每一次能力等级、评价分与经验年限的调整都有留痕</p>
          </div>
          <span v-if="assessments.length" class="count-chip">{{ assessments.length }} 条记录</span>
        </div>

        <el-timeline v-if="assessments.length" class="profile-timeline">
          <el-timeline-item
            v-for="item in assessments"
            :key="item.id"
            :timestamp="formatDateTimeFull(item.createTime)"
            placement="top"
            type="primary"
          >
            <div class="log-card">
              <div class="log-head">
                <strong>{{ item.changeSummary || '能力评估调整' }}</strong>
                <span class="log-operator">{{ item.operatorName }}</span>
              </div>
              <div v-if="item.evaluation" class="log-eval">“{{ item.evaluation }}”</div>
              <div class="log-deltas">
                <span class="delta">
                  <em>等级</em>{{ item.skillLevelBefore || '—' }}<i>→</i><b>{{ item.skillLevelAfter || '—' }}</b>
                </span>
                <span class="delta">
                  <em>评价分</em>{{ formatScore(item.assessmentScoreBefore) }}<i>→</i><b>{{ formatScore(item.assessmentScoreAfter) }}</b>
                </span>
                <span class="delta">
                  <em>从业年限</em>{{ item.experienceYearsBefore ?? 0 }} 年<i>→</i><b>{{ item.experienceYearsAfter ?? 0 }} 年</b>
                </span>
              </div>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无评估记录" :image-size="70" />
      </section>
    </template>
    <el-empty v-else-if="!loading" description="当前账号未绑定工程师档案" />
  </div>
</template>

<style scoped>
.eyebrow {
  display: inline-block;
  margin-bottom: 5px;
  font-size: 10.5px;
  line-height: 1.2;
  font-weight: 700;
  letter-spacing: 1.7px;
  color: var(--c-primary-deep);
}

.profile-page .panel {
  border-color: #e4edf0;
  border-radius: 16px;
  padding: 20px 22px;
  box-shadow: 0 10px 28px rgba(19, 67, 70, 0.035);
}

.profile-hero {
  position: relative;
  display: flex;
  align-items: stretch;
  justify-content: space-between;
  gap: 22px;
  overflow: hidden;
  padding: 23px 26px;
  border-radius: 20px;
  background:
    radial-gradient(circle at 84% 6%, rgba(131, 255, 233, 0.25), transparent 31%),
    linear-gradient(120deg, #064a48 0%, #0b7773 53%, #15a79d 100%);
  box-shadow: 0 14px 34px rgba(6, 74, 72, 0.2);
}

.profile-hero::before,
.profile-hero::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.profile-hero::before {
  width: 280px;
  height: 280px;
  right: -110px;
  top: -150px;
  border: 38px solid rgba(255, 255, 255, 0.07);
}

.profile-hero::after {
  width: 170px;
  height: 170px;
  right: 210px;
  bottom: -120px;
  background: rgba(255, 255, 255, 0.045);
}

.hero-identity {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 18px;
  flex: 1;
  min-width: 0;
}

.avatar-wrap {
  flex-shrink: 0;
}

.avatar-lg {
  display: grid;
  place-items: center;
  width: 78px;
  height: 78px;
  border: 2px solid rgba(255, 255, 255, 0.5);
  border-radius: 24px;
  color: #006b66;
  font-size: 32px;
  font-weight: 800;
  background: linear-gradient(145deg, #edfffc, #8aeadd);
  box-shadow: 0 12px 26px rgba(0, 0, 0, 0.17);
}

.identity-text {
  min-width: 0;
}

.name-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.name {
  font-size: 25px;
  font-weight: 800;
  line-height: 1.25;
  letter-spacing: 0.5px;
  color: #ffffff;
}

.level-badge {
  display: inline-flex;
  align-items: center;
  padding: 3px 10px;
  border-radius: 999px;
  background: #ffffff;
  font-size: 12px;
  font-weight: 700;
  line-height: 1.5;
}

.duty-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 9px;
  border: 1px solid rgba(255, 255, 255, 0.25);
  border-radius: 999px;
  color: rgba(255, 255, 255, 0.94);
  background: rgba(255, 255, 255, 0.08);
  font-size: 12px;
  line-height: 1.5;
}

.duty-pill.is-off {
  color: #ffe0b1;
  border-color: rgba(255, 216, 164, 0.35);
}

.duty-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #7bf5d4;
  box-shadow: 0 0 0 3px rgba(123, 245, 212, 0.14);
}

.duty-pill.is-off .duty-dot {
  background: #ffcb80;
  box-shadow: none;
}

.hero-caption {
  margin: 8px 0 0;
  color: rgba(255, 255, 255, 0.76);
  font-size: 13px;
  letter-spacing: 0.2px;
}

.hero-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 11px;
  color: rgba(255, 255, 255, 0.82);
  font-size: 12.5px;
}

.hero-meta span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.hero-meta b {
  color: #ffffff;
  font-weight: 700;
}

.meta-sep {
  width: 1px;
  height: 12px;
  background: rgba(255, 255, 255, 0.24);
}

.score-box {
  position: relative;
  z-index: 1;
  flex-shrink: 0;
  width: 255px;
  padding: 15px 17px;
  border: 1px solid rgba(255, 255, 255, 0.19);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.12);
  backdrop-filter: blur(8px);
}

.score-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.score-label {
  color: rgba(255, 255, 255, 0.77);
  font-size: 12px;
  letter-spacing: 0.2px;
}

.weight-tag {
  padding: 3px 7px;
  border-radius: 999px;
  color: rgba(255, 255, 255, 0.85);
  background: rgba(255, 255, 255, 0.14);
  font-size: 10.5px;
  white-space: nowrap;
}

.score-line {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-top: 8px;
}

.score-line strong {
  color: #ffffff;
  font-size: 33px;
  line-height: 1;
  font-weight: 800;
  letter-spacing: -0.5px;
  font-variant-numeric: tabular-nums;
}

.score-line span {
  color: rgba(255, 255, 255, 0.55);
  font-size: 12px;
}

.score-progress {
  height: 6px;
  margin-top: 11px;
  overflow: hidden;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.19);
}

.score-progress span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #a5fff1, #ffffff);
}

.score-foot {
  margin-top: 8px;
  color: rgba(255, 255, 255, 0.6);
  font-size: 11.5px;
}

.profile-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(0, 0.92fr);
  gap: 16px;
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
  letter-spacing: 0.3px;
  color: var(--t-main);
}

.section-desc {
  margin: 4px 0 0;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--t-dim);
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-top: 17px;
}

.metric-card {
  --tone: var(--c-primary);
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  padding: 13px 14px;
  border: 1px solid #eaf1f3;
  border-radius: 13px;
  background: linear-gradient(140deg, #f9fcfc 0%, color-mix(in srgb, var(--tone) 5%, #ffffff) 100%);
  transition: transform 0.2s ease, border-color 0.2s ease;
}

.metric-card:hover {
  transform: translateY(-2px);
  border-color: color-mix(in srgb, var(--tone) 25%, var(--line));
}

.metric-card.tone-primary { --tone: var(--c-primary); }
.metric-card.tone-success { --tone: var(--c-success); }
.metric-card.tone-warning { --tone: var(--c-warning); }
.metric-card.tone-purple { --tone: var(--c-purple); }

.metric-icon {
  display: grid;
  place-items: center;
  width: 37px;
  height: 37px;
  flex-shrink: 0;
  border-radius: 11px;
  color: var(--tone);
  background: color-mix(in srgb, var(--tone) 11%, #ffffff);
}

.metric-icon .el-icon {
  font-size: 18px;
}

.metric-value {
  color: var(--t-main);
  font-size: 25px;
  line-height: 1.1;
  font-weight: 800;
  letter-spacing: -0.4px;
  font-variant-numeric: tabular-nums;
}

.metric-label {
  margin-top: 4px;
  color: var(--t-sub);
  font-size: 12px;
}

.completion {
  margin-top: 18px;
  padding-top: 15px;
  border-top: 1px solid #ebf1f3;
}

.completion-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  color: var(--t-sub);
  font-size: 12.5px;
}

.completion-head b {
  color: var(--t-main);
  font-weight: 700;
}

.completion-track {
  height: 8px;
  margin-top: 9px;
  overflow: hidden;
  border-radius: 999px;
  background: #edf4f5;
}

.completion-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #11b5aa, #69d5bd);
  transition: width 0.35s ease;
}

.info-label {
  margin-top: 15px;
  color: var(--t-dim);
  font-size: 12px;
  letter-spacing: 0.2px;
}

.section-heading + .info-label {
  margin-top: 15px;
}

.skill-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 7px;
}

.skill-chip {
  display: inline-flex;
  align-items: center;
  padding: 5px 11px;
  border: 1px solid color-mix(in srgb, var(--c-primary) 22%, #ffffff);
  border-radius: 999px;
  color: var(--c-primary-deep);
  background: color-mix(in srgb, var(--c-primary) 8%, #ffffff);
  font-family: Consolas, Monaco, ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.3px;
}

.info-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 7px;
}

.info-pill {
  display: inline-flex;
  padding: 5px 10px;
  border: 1px solid #edf3f5;
  border-radius: 8px;
  color: var(--t-sub);
  background: #f8fbfc;
  font-size: 12.5px;
}

.eval-block {
  position: relative;
  margin-top: 16px;
  padding: 13px 15px 13px 18px;
  border: 1px solid color-mix(in srgb, var(--c-primary) 13%, var(--line));
  border-left: 3px solid var(--c-primary);
  border-radius: 12px;
  background: linear-gradient(135deg, #f8fcfb 0%, #f1faf7 100%);
}

.eval-block .info-label {
  margin-top: 0;
}

.evaluation {
  margin-top: 5px;
  color: var(--t-main);
  font-size: 13.5px;
  line-height: 1.8;
  white-space: pre-wrap;
}

.assess-time {
  margin-top: 10px;
  color: var(--t-dim);
  font-size: 12px;
}

.timeline-panel {
  padding-bottom: 8px;
}

.count-chip {
  flex-shrink: 0;
  margin-left: auto;
  padding: 4px 10px;
  border-radius: 999px;
  color: var(--c-primary-deep);
  background: color-mix(in srgb, var(--c-primary) 9%, #ffffff);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.profile-timeline {
  margin-top: 18px;
  padding-left: 2px;
}

.profile-timeline :deep(.el-timeline-item__timestamp) {
  color: var(--t-dim);
  font-size: 12px;
}

.log-card {
  padding: 13px 15px;
  border: 1px solid #eaf1f3;
  border-radius: 12px;
  background: linear-gradient(140deg, #f9fcfc 0%, #f5faf9 100%);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.log-card:hover {
  border-color: #d8e8e8;
  box-shadow: 0 6px 18px rgba(19, 67, 70, 0.04);
}

.log-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.log-head strong {
  color: var(--t-main);
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.5;
}

.log-operator {
  flex-shrink: 0;
  padding: 2px 8px;
  border: 1px solid #e8eff1;
  border-radius: 999px;
  color: var(--t-sub);
  background: #ffffff;
  font-size: 11.5px;
  line-height: 1.4;
  white-space: nowrap;
}

.log-eval {
  margin-top: 8px;
  color: var(--t-sub);
  font-size: 13px;
  line-height: 1.75;
}

.log-deltas {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.delta {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 9px;
  border: 1px solid #e8eff2;
  border-radius: 8px;
  color: var(--t-sub);
  background: #ffffff;
  font-size: 12px;
}

.delta em {
  margin-right: 2px;
  color: var(--t-dim);
  font-style: normal;
}

.delta i {
  margin: 0 2px;
  color: #a9b8c1;
  font-style: normal;
}

.delta b {
  color: var(--t-main);
  font-weight: 700;
}

@media (max-width: 1120px) {
  .profile-hero {
    flex-direction: column;
    align-items: stretch;
  }

  .score-box {
    width: 100%;
  }

  .profile-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .profile-hero {
    padding: 20px;
  }

  .hero-identity {
    align-items: flex-start;
  }

  .avatar-lg {
    width: 62px;
    height: 62px;
    border-radius: 18px;
    font-size: 26px;
  }

  .metric-grid {
    grid-template-columns: 1fr;
  }

  .meta-sep {
    display: none;
  }
}
</style>
