<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { getAuditLogs, getUsers, manageUser } from '@/api/users'
import { formatDateTime } from '@/utils/format'

const ROLE_OPTIONS = [
  { value: 'REPORTER', label: '提交人' },
  { value: 'ENGINEER', label: '工程师' },
  { value: 'DISPATCHER', label: '调度员' },
]
const STATUS_OPTIONS = [
  { value: 1, label: '已启用' },
  { value: 0, label: '已禁用' },
  { value: 2, label: '待审核' },
]
const ACTION_LABEL = {
  APPROVE: '审核通过',
  REJECT: '审核拒绝',
  ENABLE: '启用账号',
  DISABLE: '禁用账号',
  ROLE_CHANGE: '角色变更',
  RESET_PASSWORD: '重置密码',
  CHANGE_PASSWORD: '修改密码',
}

const loading = ref(false)
const list = ref([])
const total = ref(0)
const logs = ref([])
const filters = reactive({ keyword: '', status: null, roleCode: '', pageNum: 1, pageSize: 20 })
const dialog = reactive({
  visible: false, submitting: false, row: null,
  status: null, roleCode: '', newPassword: '', reason: '',
})

function buildParams() {
  const p = { pageNum: filters.pageNum, pageSize: filters.pageSize }
  if (filters.keyword.trim()) p.keyword = filters.keyword.trim()
  if (filters.status !== null && filters.status !== '') p.status = filters.status
  if (filters.roleCode) p.roleCode = filters.roleCode
  return p
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getUsers(buildParams())
    list.value = data?.list || []
    total.value = Number(data?.total || 0)
  } finally {
    loading.value = false
  }
}

async function fetchLogs() {
  logs.value = await getAuditLogs()
}

function refreshAll() {
  fetchList()
  fetchLogs()
}

function handleSearch() {
  filters.pageNum = 1
  fetchList()
}

function handleReset() {
  filters.keyword = ''
  filters.status = null
  filters.roleCode = ''
  filters.pageNum = 1
  fetchList()
}

function openEdit(row) {
  dialog.row = row
  dialog.status = row.status
  dialog.roleCode = row.roleCode
  dialog.newPassword = ''
  dialog.reason = ''
  dialog.visible = true
}

async function submitEdit() {
  if (!dialog.row) return
  const payload = { reason: dialog.reason.trim() || undefined }
  if (dialog.status !== dialog.row.status) payload.status = dialog.status
  if (dialog.roleCode !== dialog.row.roleCode) payload.roleCode = dialog.roleCode
  if (dialog.newPassword.trim()) payload.newPassword = dialog.newPassword.trim()
  if (!('status' in payload) && !('roleCode' in payload) && !payload.newPassword) {
    ElMessage.warning('没有需要变更的内容')
    return
  }
  dialog.submitting = true
  try {
    await manageUser(dialog.row.id, payload)
    ElMessage.success(`已更新账号 ${dialog.row.username}`)
    dialog.visible = false
    refreshAll()
  } finally {
    dialog.submitting = false
  }
}

async function toggleStatus(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      `确定${next === 1 ? '启用' : '禁用'}账号「${row.username}」吗？禁用后该账号将无法登录。`,
      '账号状态变更',
      { type: next === 1 ? 'info' : 'warning' },
    )
    await manageUser(row.id, { status: next })
    ElMessage.success(next === 1 ? '账号已启用' : '账号已禁用')
    refreshAll()
  } catch (e) {
    /* 取消或拦截器已提示 */
  }
}

function statusTag(status) {
  if (status === 1) return 'success'
  if (status === 2) return 'warning'
  return 'info'
}

onMounted(refreshAll)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">账号管理</h1>
        <p class="page-subtitle">查看全部账号，启用/禁用、调整角色、重置密码；每次变更都会留痕并通知本人</p>
      </div>
      <el-button :icon="Refresh" @click="refreshAll">刷新</el-button>
    </div>

    <div class="panel filter-bar">
      <el-input v-model="filters.keyword" placeholder="用户名 / 姓名" clearable style="width: 200px" @keyup.enter="handleSearch" />
      <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 130px">
        <el-option v-for="o in STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
      </el-select>
      <el-select v-model="filters.roleCode" placeholder="全部角色" clearable style="width: 130px">
        <el-option v-for="o in ROLE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      <span class="muted small">共 {{ total }} 个账号</span>
    </div>

    <el-tabs type="border-card">
      <el-tab-pane label="账号列表">
        <el-table v-loading="loading" :data="list" border stripe empty-text="暂无账号">
          <el-table-column label="ID" prop="id" width="60" align="center" />
          <el-table-column label="用户名" prop="username" width="140" />
          <el-table-column label="姓名" prop="realName" width="100" />
          <el-table-column label="角色" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ row.roleLabel }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTag(row.status)" effect="light">{{ row.statusLabel }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="部门" prop="dept" min-width="120">
            <template #default="{ row }">{{ row.dept || '—' }}</template>
          </el-table-column>
          <el-table-column label="手机号" prop="phone" width="130">
            <template #default="{ row }">{{ row.phone || '—' }}</template>
          </el-table-column>
          <el-table-column label="工程师档案" width="100" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.hasEngineerProfile" size="small" type="success" effect="plain">已建档</el-tag>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="row.status === 2" link disabled>待审核</el-button>
              <el-button v-else link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
                {{ row.status === 1 ? '禁用' : '启用' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination
            v-model:current-page="filters.pageNum"
            v-model:page-size="filters.pageSize"
            :total="total"
            :page-sizes="[20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            @current-change="fetchList"
            @size-change="handleSearch"
          />
        </div>
      </el-tab-pane>

      <el-tab-pane label="变更留痕">
        <el-table :data="logs" border stripe empty-text="暂无变更记录">
          <el-table-column label="账号" prop="username" width="150" />
          <el-table-column label="操作" width="120" align="center">
            <template #default="{ row }">
              <el-tag size="small" effect="light">{{ ACTION_LABEL[row.action] || row.action }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作人" prop="operatorName" width="120" />
          <el-table-column label="说明 / 备注" prop="reason" min-width="220">
            <template #default="{ row }">{{ row.reason || '—' }}</template>
          </el-table-column>
          <el-table-column label="时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="dialog.visible" title="编辑账号" width="480px" destroy-on-close>
      <template v-if="dialog.row">
        <p class="dialog-tip">
          账号 <strong>{{ dialog.row.username }}</strong>（{{ dialog.row.realName }}）· 当前 {{ dialog.row.roleLabel }} / {{ dialog.row.statusLabel }}。
          不能编辑自己的账号，修改自己的密码请用顶栏「修改密码」。
        </p>
        <el-form label-position="top">
          <el-form-item label="账号状态">
            <el-radio-group v-model="dialog.status">
              <el-radio-button :value="1">启用</el-radio-button>
              <el-radio-button :value="0">禁用</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="角色">
            <el-select v-model="dialog.roleCode" style="width: 100%">
              <el-option v-for="o in ROLE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
            <div class="muted small">改为工程师时会自动补建工程师档案</div>
          </el-form-item>
          <el-form-item label="重置密码（留空则不重置）">
            <el-input v-model="dialog.newPassword" placeholder="至少 8 位且含字母和数字" show-password clearable />
          </el-form-item>
          <el-form-item label="操作备注">
            <el-input v-model="dialog.reason" type="textarea" :rows="2" maxlength="200" show-word-limit placeholder="写入变更留痕" />
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="dialog.submitting" @click="submitEdit">保存变更</el-button>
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
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
