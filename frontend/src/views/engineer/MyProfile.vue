<script setup>
import { computed, onMounted, ref } from 'vue'
import { Refresh, User, Briefcase } from '@element-plus/icons-vue'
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
const scorePercent = computed(() => Math.round((Number(engineer.value.assessmentScore ?? 3) / 5) * 100))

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
  <div class="page" v-loading="loading">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的能力档案</h1>
        <p class="page-subtitle">能力等级、工作经验与调度员评价由调度员维护；评价分会参与 AI 分派打分</p>
      </div>
      <el-button :icon="Refresh" @click="fetchProfile">刷新</el-button>
    </div>

    <template v-if="engineer.id">
      <!-- 概览 -->
      <div class="panel profile-head">
        <div class="avatar-box">
          <span class="avatar-lg">{{ (engineer.name || '我').slice(0, 1) }}</span>
        </div>
        <div class="head-main">
          <div class="name-row">
            <span class="name">{{ engineer.name }}</span>
            <el-tag effect="dark" round size="small" :style="{ background: levelMeta.color, borderColor: levelMeta.color }">
              {{ levelMeta.label }}工程师
            </el-tag>
            <el-tag :type="engineer.onDuty === 1 ? 'success' : 'info'" size="small" effect="plain">
              {{ engineer.onDuty === 1 ? '在岗' : '离岗' }}
            </el-tag>
          </div>
          <div class="head-sub">
            <span><el-icon><Briefcase /></el-icon> {{ engineer.groupName || '未分组' }}</span>
            <span><el-icon><User /></el-icon> 从业 {{ engineer.experienceYears ?? 0 }} 年</span>
            <span>当前负载 {{ engineer.currentLoad ?? 0 }}/{{ engineer.capacity ?? 0 }}</span>
          </div>
        </div>
        <div class="score-box">
          <div class="score-label">调度员能力评价</div>
          <div class="score-value">{{ formatScore(engineer.assessmentScore) }}<small> / 5.00</small></div>
          <el-progress :percentage="scorePercent" :show-text="false" :stroke-width="8" color="#00a8a0" />
          <div class="score-hint">AI 候选打分权重 20%</div>
        </div>
      </div>

      <!-- 工作量 + 技能 -->
      <div class="grid-2">
        <div class="panel">
          <div class="card-title">工作量统计</div>
          <div class="stat-row">
            <div class="stat-item">
              <div class="stat-num">{{ profile.totalTickets ?? 0 }}</div>
              <div class="stat-label">累计接单</div>
            </div>
            <div class="stat-item">
              <div class="stat-num">{{ profile.finishedTickets ?? 0 }}</div>
              <div class="stat-label">已完成</div>
            </div>
            <div class="stat-item">
              <div class="stat-num">{{ profile.processingTickets ?? 0 }}</div>
              <div class="stat-label">进行中</div>
            </div>
            <div class="stat-item">
              <div class="stat-num">{{ formatScore(engineer.avgScore) }}</div>
              <div class="stat-label">历史验收评分</div>
            </div>
          </div>
        </div>
        <div class="panel">
          <div class="card-title">技能与经验</div>
          <div class="skill-label">技能编码</div>
          <div class="skill-tags">
            <el-tag v-for="s in skills" :key="s" effect="plain" class="skill-tag">{{ s }}</el-tag>
            <span v-if="!skills.length" class="muted">暂未登记技能</span>
          </div>
          <div class="skill-label">工作经验</div>
          <div class="exp-text">从业 {{ engineer.experienceYears ?? 0 }} 年 · {{ levelMeta.label }}工程师 · {{ engineer.groupName || '未分组' }}</div>
          <div class="skill-label">调度员评语</div>
          <div class="evaluation">{{ engineer.evaluation || '暂无评语' }}</div>
          <div class="muted small">最近评估：{{ formatDateTimeFull(engineer.assessmentTime) }}</div>
        </div>
      </div>

      <!-- 评估留痕 -->
      <div class="panel">
        <div class="card-title">能力评估记录</div>
        <el-timeline v-if="assessments.length">
          <el-timeline-item
            v-for="item in assessments"
            :key="item.id"
            :timestamp="formatDateTimeFull(item.createTime)"
            placement="top"
          >
            <div class="log-card">
              <div class="log-head">
                <strong>{{ item.changeSummary || '能力评估调整' }}</strong>
                <span class="muted small">{{ item.operatorName }}</span>
              </div>
              <div v-if="item.evaluation" class="log-eval">评语：{{ item.evaluation }}</div>
              <div class="muted small">
                等级 {{ item.skillLevelBefore || '—' }} → {{ item.skillLevelAfter || '—' }} ·
                评价分 {{ formatScore(item.assessmentScoreBefore) }} → {{ formatScore(item.assessmentScoreAfter) }} ·
                从业 {{ item.experienceYearsBefore ?? 0 }} → {{ item.experienceYearsAfter ?? 0 }} 年
              </div>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无评估记录" :image-size="70" />
      </div>
    </template>
    <el-empty v-else-if="!loading" description="当前账号未绑定工程师档案" />
  </div>
</template>

<style scoped>
.profile-head {
  display: flex;
  align-items: center;
  gap: 22px;
  margin-bottom: 16px;
}

.avatar-box {
  flex-shrink: 0;
}

.avatar-lg {
  width: 64px;
  height: 64px;
  display: grid;
  place-items: center;
  border-radius: 16px;
  color: #fff;
  font-size: 26px;
  font-weight: 600;
  background: linear-gradient(135deg, #1fc9c0, #00a8a0);
}

.head-main {
  flex: 1;
  min-width: 0;
}

.name-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.name {
  font-size: 20px;
  font-weight: 700;
}

.head-sub {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  margin-top: 10px;
  font-size: 13px;
  color: var(--t-sub);
}

.head-sub span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.score-box {
  width: 210px;
  flex-shrink: 0;
  padding-left: 20px;
  border-left: 1px solid var(--line);
}

.score-label,
.skill-label {
  font-size: 12px;
  color: var(--t-dim);
  margin-bottom: 6px;
}

.score-value {
  font-size: 26px;
  font-weight: 700;
  color: var(--c-primary);
  margin-bottom: 8px;
}

.score-value small {
  font-size: 13px;
  font-weight: 400;
  color: var(--t-dim);
}

.score-hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--t-dim);
}

.grid-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}

.stat-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  padding: 8px 0;
}

.stat-item {
  text-align: center;
}

.stat-num {
  font-size: 22px;
  font-weight: 700;
  color: var(--t-main);
}

.stat-label {
  margin-top: 4px;
  font-size: 12px;
  color: var(--t-dim);
}

.skill-label {
  margin-top: 14px;
}

.skill-label:first-of-type {
  margin-top: 4px;
}

.skill-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.skill-tag {
  font-family: monospace;
}

.exp-text {
  font-size: 13.5px;
  color: var(--t-main);
}

.evaluation {
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--t-sub);
  background: var(--bg-hover);
  border-radius: 8px;
  padding: 10px 12px;
}

.log-card {
  padding: 2px 0 6px;
}

.log-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 13.5px;
}

.log-eval {
  margin: 6px 0;
  font-size: 13px;
  color: var(--t-sub);
}

@media (max-width: 1000px) {
  .grid-2 {
    grid-template-columns: 1fr;
  }
  .profile-head {
    flex-wrap: wrap;
  }
  .score-box {
    border-left: none;
    padding-left: 0;
  }
}
</style>
