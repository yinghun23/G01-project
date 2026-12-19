<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { approveUser, getAuditLogs, getPendingUsers, rejectUser } from '@/api/users'
import { SKILL_LEVEL_OPTIONS } from '@/constants/dict'
import { formatDateTime } from '@/utils/format'

const loading = ref(false)
const logLoading = ref(false)
const pending = ref([])
const logs = ref([])

const approveDialog = reactive({ visible: false, submitting: false, row: null, groupName: '', skills: '', skillLevel: 'JUNIOR' })
const rejectDialog = reactive({ visible: false, submitting: false, row: null, reason: '' })

async function fetchPending() {
  loading.value = true
  try {
    pending.value = await getPendingUsers()
  } finally {
    loading.value = false
  }
}

async function fetchLogs() {
  logLoading.value = true
  try {
    logs.value = await getAuditLogs()
  } finally {
    logLoading.value = false
  }
}

function refreshAll() {
  fetchPending()
  fetchLogs()
}

function openApprove(row) {
  approveDialog.row = row
  approveDialog.groupName = ''
  approveDialog.skills = ''
  approveDialog.skillLevel = 'JUNIOR'
  approveDialog.visible = true
}

async function submitApprove() {
  if (!approveDialog.row) return
  approveDialog.submitting = true
  try {
    await approveUser(approveDialog.row.id, {
      groupName: approveDialog.groupName.trim() || undefined,
      skills: approveDialog.skills.trim() || undefined,
      skillLevel: approveDialog.skillLevel,
    })
    ElMessage.success(`已通过 ${approveDialog.row.username} 的注册申请，工程师档案已自动建立`)
    approveDialog.visible = false
    refreshAll()
  } finally {
    approveDialog.submitting = false
  }
}

function openReject(row) {
  rejectDialog.row = row
  rejectDialog.reason = ''
  rejectDialog.visible = true
}

async function submitReject() {
  if (!rejectDialog.row) return
  rejectDialog.submitting = true
  try {
    await rejectUser(rejectDialog.row.id, rejectDialog.reason.trim() || undefined)
    ElMessage.success('已拒绝该注册申请')
    rejectDialog.visible = false
    refreshAll()
  } finally {
    rejectDialog.submitting = false
  }
}

function actionLabel(action) {
  return action === 'APPROVE' ? '审核通过' : action === 'REJECT' ? '审核拒绝' : action
}

onMounted(refreshAll)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">账号审核</h1>
        <p class="page-subtitle">工程师注册后进入待审核列表，通过后才可登录并进入 AI 候选池</p>
      </div>
      <el-button :icon="Refresh" @click="refreshAll">刷新</el-button>
    </div>

    <el-tabs type="border-card">
      <el-tab-pane :label="`待审核账号 (${pending.length})`" name="pending">
        <el-table v-loading="loading" :data="pending" border stripe empty-text="暂无待审核账号">
          <el-table-column label="用户名" prop="username" width="150" />
          <el-table-column label="姓名" prop="realName" width="110" />
          <el-table-column label="角色" width="100" align="center">
            <template #default="{ row }">{{ row.roleLabel || '工程师' }}</template>
          </el-table-column>
          <el-table-column label="手机号" prop="phone" width="140">
            <template #default="{ row }">{{ row.phone || '—' }}</template>
          </el-table-column>
          <el-table-column label="部门 / 院系" prop="dept" min-width="140">
            <template #default="{ row }">{{ row.dept || '—' }}</template>
          </el-table-column>
          <el-table-column label="账号状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag type="warning" effect="light">{{ row.statusLabel || '待审核' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="注册时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="170" fixed="right">
            <template #default="{ row }">
              <el-button link type="success" @click="openApprove(row)">通过</el-button>
              <el-button link type="danger" @click="openReject(row)">拒绝</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="审核记录" name="logs">
        <el-table v-loading="logLoading" :data="logs" border stripe empty-text="暂无审核记录">
          <el-table-column label="被审核账号" prop="username" width="150" />
          <el-table-column label="审核结果" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="row.action === 'APPROVE' ? 'success' : 'danger'" effect="light">
                {{ actionLabel(row.action) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="审核人" prop="operatorName" width="120" />
          <el-table-column label="备注 / 拒绝原因" prop="reason" min-width="200">
            <template #default="{ row }">{{ row.reason || '—' }}</template>
          </el-table-column>
          <el-table-column label="审核时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 审核通过：可顺带指定班组与技能 -->
    <el-dialog v-model="approveDialog.visible" title="审核通过 · 建立工程师档案" width="480px" destroy-on-close>
      <template v-if="approveDialog.row">
        <p class="dialog-tip">
          账号 <strong>{{ approveDialog.row.username }}</strong>（{{ approveDialog.row.realName }}）审核通过后即可登录，
          并自动建立工程师档案；以下信息可选，留空使用默认值。
        </p>
        <el-form label-position="top">
          <el-form-item label="所属班组">
            <el-input v-model="approveDialog.groupName" placeholder="默认：待分配组" clearable />
          </el-form-item>
          <el-form-item label="技能编码（逗号分隔）">
            <el-input v-model="approveDialog.skills" placeholder="默认：OTHER，如 AC,ELEC" clearable />
          </el-form-item>
          <el-form-item label="初始能力等级">
            <el-select v-model="approveDialog.skillLevel" style="width: 100%">
              <el-option v-for="item in SKILL_LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button @click="approveDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="approveDialog.submitting" @click="submitApprove">确认通过</el-button>
      </template>
    </el-dialog>

    <!-- 审核拒绝 -->
    <el-dialog v-model="rejectDialog.visible" title="拒绝注册申请" width="420px" destroy-on-close>
      <p class="dialog-tip">
        拒绝后 <strong>{{ rejectDialog.row?.username }}</strong> 的账号将被禁用，无法登录。
      </p>
      <el-input v-model="rejectDialog.reason" type="textarea" :rows="3" maxlength="255" show-word-limit
                placeholder="填写拒绝原因（选填，会记入审核留痕）" />
      <template #footer>
        <el-button @click="rejectDialog.visible = false">取消</el-button>
        <el-button type="danger" :loading="rejectDialog.submitting" @click="submitReject">确认拒绝</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.dialog-tip {
  margin: 0 0 14px;
  font-size: 13px;
  color: #475569;
  line-height: 1.7;
}
</style>
