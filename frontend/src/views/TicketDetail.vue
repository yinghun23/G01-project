<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Document, EditPen, Lock, MagicStick, Picture, Plus, Upload } from '@element-plus/icons-vue'
import { getSuggestionDetail, getTicketActions, getTicketDetail } from '@/api/tickets'
import {
  deleteAttachment, getAttachmentBlob, getAttachments, uploadAttachment,
} from '@/api/attachments'
import { getCategories, getEngineers } from '@/api/master'
import {
  acceptancePass,
  acceptanceReject,
  acceptTicket,
  adoptSuggestion,
  appendRecord,
  assignTicket,
  forceClose,
  newRequestId,
  recallTicket,
  rejectSuggestion,
  submitResult,
  updateTicketInfo,
} from '@/api/ticketWrite'
import { useAuthStore } from '@/stores/auth'
import { canDo } from '@/utils/permission'
import { ACTION_LABEL, PRIORITY_OPTIONS, ROLE_LABEL, SKILL_LEVEL_META, STATUS_META } from '@/constants/dict'
import { formatConfidence, formatDateTimeFull, formatScore } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'
import PriorityTag from '@/components/PriorityTag.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const loading = ref(false)
const suggestionLoading = ref(false)
const ticket = ref(null)
const suggestion = ref(null)
// 后端 GET /api/tickets/{id}/actions 返回的可用操作；null 表示未取到（回退本地矩阵）
const serverActions = ref(null)
const activeTab = ref('records')

const isDispatcher = computed(() => auth.role === 'DISPATCHER')
// 后端对非归属人（非提交人本人 / 非被派工程师 / 非调度员）只下发简略信息
const fullDetail = computed(() => ticket.value?.fullDetail !== false)

// 每次异步返回时都比对当前路由 id，避免快速切换工单时旧响应覆盖新工单
async function loadDetail() {
  const id = route.params.id
  loading.value = true
  try {
    const data = await getTicketDetail(id)
    if (route.params.id === id) ticket.value = data
  } catch (e) {
    if (route.params.id === id) ticket.value = null
  } finally {
    if (route.params.id === id) loading.value = false
  }
}

async function loadSuggestion() {
  if (!isDispatcher.value) {
    suggestion.value = null
    return
  }
  const id = route.params.id
  suggestionLoading.value = true
  try {
    const data = await getSuggestionDetail(id, { silentError: true })
    if (route.params.id === id) suggestion.value = data
  } catch (e) {
    if (route.params.id === id) suggestion.value = null
  } finally {
    if (route.params.id === id) suggestionLoading.value = false
  }
}

async function loadActions() {
  const id = route.params.id
  try {
    const list = await getTicketActions(id, { silentError: true })
    if (route.params.id === id) serverActions.value = Array.isArray(list) ? list : null
  } catch (e) {
    if (route.params.id === id) serverActions.value = null
  }
}

async function refreshAll() {
  await loadDetail()
  await Promise.all([loadSuggestion(), loadActions(), loadAttachments()])
}

/* ---------------- 附件 ---------------- */
const attachments = ref([])
const attachmentUrls = reactive({})

function isImage(a) {
  return (a.contentType || '').startsWith('image/') || /\.(png|jpe?g|gif|webp|bmp)$/i.test(a.fileName || '')
}

async function loadAttachments() {
  if (!fullDetail.value || !ticket.value?.id) {
    attachments.value = []
    return
  }
  try {
    attachments.value = await getAttachments(ticket.value.id)
  } catch (e) {
    attachments.value = []
    return
  }
  for (const a of attachments.value) {
    if (attachmentUrls[a.id]) continue
    try {
      const blob = await getAttachmentBlob(ticket.value.id, a.id)
      attachmentUrls[a.id] = URL.createObjectURL(blob)
    } catch (e) {
      /* 拦截器已提示 */
    }
  }
}

async function customUpload({ file }) {
  try {
    await uploadAttachment(ticket.value.id, file)
    ElMessage.success('附件上传成功')
    await loadAttachments()
  } catch (e) {
    /* 拦截器已提示 */
  }
}

async function removeAttachment(a) {
  try {
    await ElMessageBox.confirm(`确定删除附件「${a.fileName}」吗？`, '删除附件', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await deleteAttachment(ticket.value.id, a.id)
    if (attachmentUrls[a.id]) {
      URL.revokeObjectURL(attachmentUrls[a.id])
      delete attachmentUrls[a.id]
    }
    ElMessage.success('附件已删除')
    await loadAttachments()
  } catch (e) {
    /* 拦截器已提示 */
  }
}

onMounted(refreshAll)

// 同一路由组件内从 /tickets/14 跳到 /tickets/18 时，组件不会重建，必须手动重置并重新加载
watch(
  () => route.params.id,
  (id, oldId) => {
    if (!id || id === oldId) return
    ticket.value = null
    suggestion.value = null
    serverActions.value = null
    activeTab.value = 'records'
    editDialog.visible = false
    invalidAssignError.value = ''
    pendingRequestIds.clear()
    refreshAll()
  }
)

const records = computed(() => ticket.value?.records || [])
const statusLogs = computed(() => ticket.value?.statusLogs || [])
const latest = computed(() => ticket.value?.latestSuggestion || null)

function toTimestamp(value) {
  if (!value) return 0
  const time = new Date(String(value).replace(' ', 'T')).getTime()
  return Number.isNaN(time) ? 0 : time
}

// 调度员编辑工单后，旧的 AI 建议可能已经不再对应当前标题/描述/分类。
const suggestionStale = computed(() => {
  const createdAt = suggestion.value?.createdAt || latest.value?.createdAt
  if (!createdAt) return false
  const created = toTimestamp(createdAt)
  return records.value.some(
    (r) => r.action === 'EDIT_TICKET' && toTimestamp(r.createTime) > created
  )
})

const hasValidSuggestion = computed(() => {
  const s = suggestion.value
  if (s) return !!(s.suggestedCategoryId || s.suggestedEngineerId)
  const l = latest.value
  return !!(l && (l.suggestedCategoryId || l.suggestedEngineerId))
})

// 采纳接口要求传建议工程师的 userId；suggestedEngineerId 是工程师档案 id（engineer.id），
// 只有能对应到账号时才允许点「采纳」，否则请走人工派单。
const adoptable = computed(() => {
  const engId = suggestion.value?.suggestedEngineerId ?? latest.value?.suggestedEngineerId
  return hasValidSuggestion.value && !!engId
})

const lowConfidence = computed(() => !!suggestion.value?.lowConfidence)

const roleListPath = computed(() => {
  if (auth.role === 'REPORTER') return '/reporter/tickets'
  if (auth.role === 'ENGINEER') return '/engineer/tickets'
  return '/dispatcher/tickets'
})

function goBack() {
  if (window.history.length > 1) router.back()
  else router.push(roleListPath.value)
}

function statusText(code) {
  return STATUS_META[code]?.label || code || '—'
}

function recordActionLabel(action) {
  return ACTION_LABEL[action] || action || '操作'
}

/* ---------------- 可执行操作 ---------------- */
const ACTION_DEFS = [
  { key: 'ADOPT', label: '采纳建议', type: 'primary' },
  { key: 'REJECT', label: '驳回建议', type: 'warning' },
  { key: 'ASSIGN', label: '人工派单', type: 'primary', plain: true },
  { key: 'ACCEPT', label: '接单', type: 'primary' },
  { key: 'SUBMIT_RESULT', label: '提交处理结果', type: 'primary' },
  { key: 'APPEND_RECORD', label: '追加处理记录', plain: true },
  { key: 'ACCEPTANCE_PASS', label: '验收通过', type: 'success' },
  { key: 'ACCEPTANCE_REJECT', label: '验收不通过', type: 'danger', plain: true },
  { key: 'RECALL', label: '回收订单', type: 'warning', plain: true },
  { key: 'FORCE_CLOSE', label: '强制关闭', type: 'danger', plain: true },
]

// 本地矩阵（含归属校验）∩ 后端 /actions 返回的允许操作
const actions = computed(() => {
  const t = ticket.value
  const u = auth.user
  if (!t || !u) return []
  return ACTION_DEFS.filter((d) => {
    if (!canDo(d.key, t, u)) return false
    if (serverActions.value !== null && !serverActions.value.includes(d.key)) return false
    return true
  }).map((d) => ({
    ...d,
    disabled: d.key === 'ADOPT' && !adoptable.value,
    hint: d.key === 'ADOPT' && !adoptable.value ? '没有可采纳的有效建议（或缺少建议工程师），请人工派单' : '',
  }))
})

const canAssign = computed(() => actions.value.some((a) => a.key === 'ASSIGN'))
const canAdopt = computed(() => actions.value.some((a) => a.key === 'ADOPT' && !a.disabled))
const canReject = computed(() => actions.value.some((a) => a.key === 'REJECT'))
const canRecall = computed(() => actions.value.some((a) => a.key === 'RECALL'))

// 状态机演示：调度员对不可派单状态仍保留“派单”按钮，由后端状态机实际拒绝，而不是前端隐藏按钮。
const invalidStateAssign = computed(() => {
  if (!ticket.value || !isDispatcher.value || ticket.value.fullDetail === false) return false
  return !['SUBMITTED', 'AI_SUGGESTED'].includes(ticket.value.status)
})
const invalidAssignError = ref('')

// AI 建议工程师在候选列表里对应的系统账号（派单接口要 userId，不是 engineer.id）
const suggestedUserId = computed(() => {
  const s = suggestion.value
  const engId = s?.suggestedEngineerId ?? latest.value?.suggestedEngineerId
  if (!engId) return null
  const cand = s?.candidates?.find((c) => c.engineerId === engId)
  return cand?.userId ?? null
})

// 用 ASSIGN 走「按 AI 建议派单」：打开人工派单弹窗并预选建议工程师
function assignSuggested() {
  if (!suggestedUserId.value) {
    ElMessage.warning('未匹配到建议工程师对应的系统账号，请在人工派单里手动选择')
    handleAction('ASSIGN')
    return
  }
  assignToCandidate({ userId: suggestedUserId.value })
}

// 建议卡片里的状态化提示：让调度员知道下一步怎么走到 AI 建议分派
const suggestionFlowHint = computed(() => {
  const status = ticket.value?.status
  if (suggestion.value?.adopted === 1) return '该建议已被采纳'
  if (suggestion.value?.rejectReason) return '该建议已被驳回，可人工派单或按建议重新分派'
  if (canAdopt.value) return '可直接采纳 AI 建议完成分派，也可驳回或人工派单'
  if (canAssign.value) return '当前状态可派单，可按 AI 建议选择工程师'
  if (canRecall.value) return '工单已派单，可先「回收订单」再按 AI 建议重新分派'
  return '当前状态下不可分派'
})

/* ---------------- 操作弹窗 ---------------- */
const dialog = reactive({
  visible: false,
  action: '',
  submitting: false,
  text: '',
  targetUserId: null,
  options: [],
  loadingOptions: false,
  files: [],
})

// 验收评分弹窗：提交人打分后写回工程师历史平均评分，AI 候选打分随真实表现变化
const rateDialog = reactive({ visible: false, score: 5, submitting: false })

// 调度员编辑工单基础信息：不改变状态机，保存后刷新详情并记录操作留痕
const editDialog = reactive({
  visible: false,
  submitting: false,
  loadingCategories: false,
  categories: [],
  form: { title: '', description: '', location: '', categoryId: null, priority: 2, version: 0 },
})

async function openEditDialog() {
  const t = ticket.value
  if (!t || !isDispatcher.value) return
  editDialog.form.title = t.title || ''
  editDialog.form.description = t.description || ''
  editDialog.form.location = t.location || ''
  editDialog.form.categoryId = t.categoryId ?? null
  editDialog.form.priority = t.priority ?? 2
  editDialog.form.version = t.version ?? 0
  editDialog.visible = true
  editDialog.loadingCategories = true
  try {
    const data = await getCategories({ pageNum: 1, pageSize: 100 })
    editDialog.categories = data?.list || []
  } catch (e) {
    editDialog.categories = []
  } finally {
    editDialog.loadingCategories = false
  }
}

async function submitEditInfo() {
  const form = editDialog.form
  if (!form.title.trim()) {
    ElMessage.warning('请填写工单标题')
    return
  }
  if (!form.description.trim()) {
    ElMessage.warning('请填写问题描述')
    return
  }
  if (!form.location.trim()) {
    ElMessage.warning('请填写地点')
    return
  }
  if (!form.categoryId) {
    ElMessage.warning('请选择工单分类')
    return
  }
  editDialog.submitting = true
  try {
    await updateTicketInfo(ticket.value.id, {
      title: form.title.trim(),
      description: form.description.trim(),
      location: form.location.trim(),
      categoryId: form.categoryId,
      priority: form.priority,
      version: form.version,
    })
    ElMessage.success('工单信息已更新')
    editDialog.visible = false
    await refreshAll()
  } catch (e) {
    /* 具体错误（参数校验、分类不存在、乐观锁冲突、越权）由拦截器提示 */
  } finally {
    editDialog.submitting = false
  }
}

const DIALOG_META = {
  REJECT: {
    title: '驳回 AI 建议',
    tip: '驳回后工单退回「已提交」，请填写驳回原因（必填，不超过 255 字）。',
    placeholder: '例如：建议工程师方向不对，应派给网络组',
    required: true,
    maxLength: 255,
  },
  RECALL: {
    title: '回收订单',
    tip: '回收后工单退回「已提交」并清空处理人，可重新派单；请填写回收原因（必填，不超过 255 字），该操作会留下状态日志与处理记录。',
    placeholder: '例如：工程师临时不在岗，需要重新分派',
    required: true,
    maxLength: 255,
  },
  FORCE_CLOSE: {
    title: '强制关闭工单',
    tip: '强制关闭后工单进入终态，无法再次流转，请填写原因（必填，不超过 255 字）。',
    placeholder: '请填写强制关闭原因',
    required: true,
    maxLength: 255,
  },
  ACCEPTANCE_REJECT: {
    title: '验收不通过（返工）',
    tip: '工单保持「处理中」，返工次数 +1，请填写不通过原因（必填，不超过 255 字）。',
    placeholder: '请描述仍需处理的问题',
    required: true,
    maxLength: 255,
  },
  SUBMIT_RESULT: {
    title: '提交处理结果',
    tip: '提交后工单仍为「处理中」，等待提交人验收；可同时选择上传现场图片（文本不超过 500 字）。',
    placeholder: '请描述处理过程与结果（必填）',
    required: true,
    maxLength: 500,
  },
  APPEND_RECORD: {
    title: '追加处理记录',
    tip: '仅追加一条处理记录，不改变工单状态（不超过 500 字）。',
    placeholder: '请填写当前处理进展',
    required: true,
    maxLength: 500,
  },
  ASSIGN: {
    title: '人工派单',
    tip: '选择一名在岗且未满负荷的工程师，派单后工单进入「已派单」。',
    required: false,
    maxLength: 0,
  },
}

const CONFIRM_META = {
  ACCEPT: { title: '接单', message: '确认接受该工单并开始处理吗？' },
  ACCEPTANCE_PASS: { title: '验收通过', message: '确认验收通过并关闭工单吗？' },
}

const currentDialogMeta = computed(
  () => DIALOG_META[dialog.action] || { title: '', tip: '', placeholder: '', required: true, maxLength: 255 }
)

// 采纳：suggestedEngineerId 是 engineer.id，接口需要 sys_user.id（候选里的 userId）
async function resolveAdoptUserId() {
  const s = suggestion.value
  const engId = s?.suggestedEngineerId ?? latest.value?.suggestedEngineerId
  if (!engId) return null
  const cand = s?.candidates?.find((c) => c.engineerId === engId)
  if (cand?.userId) return cand.userId
  try {
    const data = await getEngineers({ pageNum: 1, pageSize: 50 })
    const hit = (data?.list || []).find((e) => e.id === engId)
    return hit?.userId || null
  } catch (e) {
    return null
  }
}

async function handleAction(action) {
  if (action === 'ASSIGN') invalidAssignError.value = ''

  // 采纳建议：确认框 → adopt（带建议工程师 userId）
  if (action === 'ADOPT') {
    const targetUserId = await resolveAdoptUserId()
    if (!targetUserId) {
      ElMessage.warning('未匹配到建议工程师对应的系统账号，请使用「人工派单」')
      return
    }
    const name =
      suggestion.value?.suggestedEngineerName || latest.value?.suggestedEngineerName || '建议工程师'
    try {
      await ElMessageBox.confirm(`确认采纳 AI 建议，并把工单派给「${name}」吗？`, '采纳 AI 建议', {
        type: 'warning',
        confirmButtonText: '确认采纳',
        cancelButtonText: '取消',
      })
    } catch (e) {
      return
    }
    try {
      await adoptSuggestion(ticket.value.id, targetUserId, requestIdFor('ADOPT'))
      pendingRequestIds.delete('ADOPT')
      ElMessage.success(`已采纳建议，工单已派给 ${name}`)
      await refreshAll()
    } catch (e) {
      await syncAfterFailure(e, 'ADOPT')
      /* 具体错误已由拦截器提示（非法流转 / 越权等） */
    }
    return
  }

  // 验收通过：先弹评分，再执行关闭
  if (action === 'ACCEPTANCE_PASS') {
    rateDialog.score = 5
    rateDialog.visible = true
    return
  }

  // 无需填写内容的操作：确认框 → 直接调用
  if (action === 'ACCEPT') {
    const meta = CONFIRM_META[action]
    try {
      await ElMessageBox.confirm(meta.message, meta.title, {
        type: 'warning',
        confirmButtonText: '确认',
        cancelButtonText: '取消',
      })
    } catch (e) {
      return
    }
    try {
      await runAction(action)
      ElMessage.success('操作成功')
      await refreshAll()
    } catch (e) {
      await syncAfterFailure(e, action)
      /* 具体错误已由拦截器提示（非法流转 / 越权 / 乐观锁冲突等） */
    }
    return
  }

  // 需要弹窗收集内容
  dialog.action = action
  dialog.text = ''
  dialog.targetUserId = null
  dialog.options = []
  dialog.files = []
  dialog.visible = true
  if (action === 'ASSIGN') await loadAssignOptions()
}

function handleResultUploadExceed() {
  ElMessage.warning('一次最多选择 6 张图片')
}

async function loadAssignOptions() {
  dialog.loadingOptions = true
  const aiUserId = suggestedUserId.value
  try {
    if (suggestion.value?.candidates?.length) {
      // 候选 VO 同时带 engineerId（档案 id）与 userId（账号 id），派单接口要传 userId
      dialog.options = suggestion.value.candidates.map((c) => ({
        userId: c.userId,
        name: c.name,
        groupName: '',
        skills: c.skills,
        currentLoad: c.currentLoad,
        capacity: c.capacity,
        onDuty: c.onDuty,
        aiRecommended: c.userId === aiUserId,
      }))
    } else {
      const data = await getEngineers({ pageNum: 1, pageSize: 50, onDuty: 1 })
      dialog.options = (data?.list || []).map((e) => ({
        userId: e.userId,
        name: e.name,
        groupName: e.groupName,
        skills: e.skills,
        currentLoad: e.currentLoad,
        capacity: e.capacity,
        onDuty: e.onDuty,
        aiRecommended: e.userId === aiUserId,
      }))
    }
    // 派单弹窗默认带出「AI 建议分派选项」；若由派给 TA 打开则保留调用方指定的候选
    if (!dialog.targetUserId && dialog.options.some((o) => o.aiRecommended)) {
      dialog.targetUserId = aiUserId
    }
  } catch (e) {
    dialog.options = []
  } finally {
    dialog.loadingOptions = false
  }
}

function assignToCandidate(candidate) {
  handleAction('ASSIGN').then(() => {
    dialog.targetUserId = candidate.userId
  })
}

async function submitDialog() {
  const action = dialog.action
  const meta = currentDialogMeta.value
  if (action === 'ASSIGN') {
    if (!dialog.targetUserId) {
      ElMessage.warning('请选择要派单的工程师')
      return
    }
  } else if (meta.required && !dialog.text.trim()) {
    ElMessage.warning('请填写必填内容')
    return
  }

  dialog.submitting = true
  try {
    await runAction(action, { text: dialog.text.trim(), targetUserId: dialog.targetUserId })
    if (action === 'SUBMIT_RESULT') {
      const files = (dialog.files || []).map((f) => f.raw).filter(Boolean)
      let failedImages = 0
      for (const file of files) {
        try {
          await uploadAttachment(ticket.value.id, file)
        } catch (e) {
          failedImages += 1
        }
      }
      if (failedImages) {
        ElMessage.warning(`处理结果已提交，但有 ${failedImages} 张图片上传失败，可在「工单附件」区域重新上传`)
      } else {
        ElMessage.success(files.length ? `操作成功，已上传 ${files.length} 张图片` : '操作成功')
      }
    } else {
      ElMessage.success('操作成功')
    }
    dialog.visible = false
    await refreshAll()
  } catch (e) {
    const ambiguous = isAmbiguousFailure(e)
    // 网络异常/超时：服务端可能已执行成功，关闭弹窗并刷新详情，避免用户对着旧状态重复提交
    if (ambiguous) dialog.visible = false
    if (action === 'ASSIGN' && invalidStateAssign.value && !ambiguous) {
      invalidAssignError.value = e?.message || '后端状态机拒绝了本次派单'
      dialog.visible = false
    }
    await syncAfterFailure(e, action)
    /* 具体错误已由拦截器提示 */
  } finally {
    dialog.submitting = false
  }
}

async function submitRate() {
  rateDialog.submitting = true
  try {
    await runAction('ACCEPTANCE_PASS', { score: rateDialog.score })
    ElMessage.success('验收通过，评分已计入工程师档案')
    rateDialog.visible = false
    await refreshAll()
  } catch (e) {
    await syncAfterFailure(e, 'ACCEPTANCE_PASS')
  } finally {
    rateDialog.submitting = false
  }
}

/* ---------------- 幂等键与失败兜底 ---------------- */
// 同一次操作在网络重试时复用同一个 requestId（提交工单的幂等回放最完整）
const pendingRequestIds = new Map()
function requestIdFor(action) {
  if (!pendingRequestIds.has(action)) pendingRequestIds.set(action, newRequestId())
  return pendingRequestIds.get(action)
}

// 网络异常/超时且没有拿到服务端任何响应：操作结果不确定
function isAmbiguousFailure(e) {
  return !e?.response && e?.code == null
}

// 写操作失败后统一刷新详情：可能是他人已流转 / 乐观锁冲突，也可能网络异常但服务端已成功。
// 服务端已明确响应（HTTP 错误或业务码）则丢弃旧幂等键；结果不确定时保留，供重试复用。
async function syncAfterFailure(e, action) {
  const ambiguous = isAmbiguousFailure(e)
  if (!ambiguous) pendingRequestIds.delete(action)
  await refreshAll()
  if (ambiguous) {
    ElMessage.info('已刷新工单最新状态，请确认操作是否已生效，再决定是否重试')
  }
}

async function runAction(action, { text = '', targetUserId = null, score = null } = {}) {
  const id = ticket.value.id
  const requestId = requestIdFor(action)
  let result
  switch (action) {
    case 'REJECT':
      result = await rejectSuggestion(id, text, requestId)
      break
    case 'ASSIGN':
      result = await assignTicket(id, targetUserId, requestId)
      break
    case 'ACCEPT':
      result = await acceptTicket(id, requestId)
      break
    case 'SUBMIT_RESULT':
      result = await submitResult(id, text, requestId)
      break
    case 'APPEND_RECORD':
      result = await appendRecord(id, text, requestId)
      break
    case 'ACCEPTANCE_PASS':
      result = await acceptancePass(id, requestId, score)
      break
    case 'ACCEPTANCE_REJECT':
      result = await acceptanceReject(id, text, requestId)
      break
    case 'RECALL':
      result = await recallTicket(id, text, requestId)
      break
    case 'FORCE_CLOSE':
      result = await forceClose(id, text, requestId)
      break
    default:
      throw new Error('未知操作')
  }
  pendingRequestIds.delete(action)
  return result
}
</script>

<template>
  <div class="page" v-loading="loading">
    <!-- 头部 -->
    <div v-if="ticket" class="detail-head">
      <div class="detail-head-left">
        <el-button circle :icon="ArrowLeft" @click="goBack" />
        <div>
          <div class="detail-no mono">{{ ticket.ticketNo }}</div>
          <h1 class="detail-title">{{ ticket.title }}</h1>
        </div>
      </div>
      <div class="detail-head-right">
        <StatusTag :status="ticket.status" />
        <PriorityTag :value="ticket.priority" />
        <span v-if="ticket.reworkCount > 0" class="rework-tag">返工 {{ ticket.reworkCount }} 次</span>
        <el-button
          v-if="isDispatcher && fullDetail"
          size="small"
          :icon="EditPen"
          @click="openEditDialog"
        >
          编辑工单
        </el-button>
        <span v-if="!fullDetail" class="restricted-pill"><el-icon><Lock /></el-icon>受限视图</span>
      </div>
    </div>

    <template v-if="ticket">
      <div v-if="!fullDetail" class="restricted-banner" role="status">
        <span class="restricted-banner-icon"><el-icon><Lock /></el-icon></span>
        <div class="restricted-banner-copy">
          <div class="restricted-banner-title">数据级保护已生效：仅可查看简略信息</div>
          <p>
            你不是该工单的提交人或当前处理人（当前身份：{{ ROLE_LABEL[auth.role] || auth.role }}）。
            问题描述、联系方式、AI 建议、处理记录和附件已隐藏，操作按钮也不会显示；
            只有归属人与调度员可以查看完整详情。
          </p>
        </div>
        <span class="restricted-banner-tag">RESTRICTED</span>
      </div>
      <el-alert
        v-if="ticket.reworkCount >= 2"
        type="error"
        :closable="false"
        show-icon
        :title="`该工单已返工 ${ticket.reworkCount} 次，建议调度员介入处理`"
      />
      <el-alert
        v-if="invalidAssignError"
        type="error"
        :closable="false"
        show-icon
        title="该订单状态无法继续派单"
        :description="`后端状态机拒绝了本次派单请求：${invalidAssignError}。工单状态没有被修改。`"
        class="state-reject-alert"
      />

      <!-- 操作栏 -->
      <div
        v-if="fullDetail && (actions.length || invalidStateAssign)"
        class="panel action-bar"
        :class="{ 'action-bar-invalid': invalidStateAssign }"
      >
        <span class="action-hint">
          {{ invalidStateAssign ? '状态机校验：当前状态不可派单，点击「派单」验证后端会拒绝：' : '当前状态与角色可执行：' }}
        </span>
        <div class="action-buttons">
          <el-tooltip
            v-for="a in actions"
            :key="a.key"
            :content="a.hint"
            :disabled="!a.hint"
            placement="top"
          >
            <span>
              <el-button
                :type="a.type || undefined"
                :plain="a.plain"
                :disabled="a.disabled"
                @click="handleAction(a.key)"
              >
                {{ a.label }}
              </el-button>
            </span>
          </el-tooltip>
          <el-tooltip
            v-if="invalidStateAssign"
            content="当前状态不允许派单；点击后会提交给后端，由状态机拦截拒绝"
            placement="top"
          >
            <span>
              <el-button type="primary" plain @click="handleAction('ASSIGN')">派单</el-button>
            </span>
          </el-tooltip>
        </div>
      </div>

      <!-- 基本信息 -->
      <div class="panel">
        <h3 class="panel-title"><el-icon><Document /></el-icon>基本信息</h3>
        <div class="kv-grid">
          <div class="kv">
            <span class="k">工单分类</span>
            <span class="v">{{ ticket.categoryName || '—' }}</span>
          </div>
          <div v-if="fullDetail" class="kv">
            <span class="k">地点</span>
            <span class="v">{{ ticket.location || '—' }}</span>
          </div>
          <div class="kv">
            <span class="k">提交人</span>
            <span class="v">
              {{ ticket.reporterName || '—' }}
              <span v-if="ticket.reporterPhone" class="muted small">{{ ticket.reporterPhone }}</span>
            </span>
          </div>
          <div class="kv">
            <span class="k">处理人</span>
            <span class="v">
              {{ ticket.assigneeName || '未派单' }}
              <span v-if="ticket.assigneePhone" class="muted small">{{ ticket.assigneePhone }}</span>
            </span>
          </div>
          <div class="kv">
            <span class="k">提交时间</span>
            <span class="v">{{ formatDateTimeFull(ticket.submitTime) }}</span>
          </div>
          <template v-if="fullDetail">
            <div class="kv">
              <span class="k">派单时间</span>
              <span class="v">{{ formatDateTimeFull(ticket.assignTime) }}</span>
            </div>
            <div class="kv">
              <span class="k">接单时间</span>
              <span class="v">{{ formatDateTimeFull(ticket.acceptTime) }}</span>
            </div>
            <div class="kv">
              <span class="k">完工时间</span>
              <span class="v">{{ formatDateTimeFull(ticket.finishTime) }}</span>
            </div>
            <div class="kv">
              <span class="k">关闭时间</span>
              <span class="v">{{ formatDateTimeFull(ticket.closeTime) }}</span>
            </div>
            <div v-if="ticket.score" class="kv">
              <span class="k">验收评分</span>
              <span class="v"><el-rate :model-value="ticket.score" disabled size="small" /> {{ ticket.score }}.00</span>
            </div>
          </template>
        </div>

        <div v-if="fullDetail" class="desc-block">
          <div class="k">问题描述</div>
          <p class="desc-text">{{ ticket.description }}</p>
        </div>
      </div>

      <!-- 工单附件（简略视图不展示） -->
      <div v-if="fullDetail" class="panel">
        <div class="panel-title-row">
          <h3 class="panel-title"><el-icon><Picture /></el-icon>工单附件 ({{ attachments.length }})</h3>
          <el-upload :show-file-list="false" :http-request="customUpload" accept="image/*,.pdf,.doc,.docx,.txt">
            <el-button size="small" :icon="Upload">上传附件</el-button>
          </el-upload>
        </div>
        <div v-if="!attachments.length" class="muted small">暂无附件，可上传现场照片或说明文件（单个 ≤10MB）。</div>
        <div v-else class="attach-grid">
          <div v-for="a in attachments" :key="a.id" class="attach-item">
            <el-image v-if="isImage(a) && attachmentUrls[a.id]" :src="attachmentUrls[a.id]"
                      fit="cover" class="attach-thumb" :preview-src-list="[attachmentUrls[a.id]]" />
            <div v-else class="attach-file"><el-icon :size="28"><Document /></el-icon></div>
            <div class="attach-name" :title="a.fileName">{{ a.fileName }}</div>
            <div class="attach-ops">
              <a v-if="attachmentUrls[a.id]" :href="attachmentUrls[a.id]" :download="a.fileName">下载</a>
              <el-button link type="danger" @click="removeAttachment(a)">删除</el-button>
            </div>
          </div>
        </div>
      </div>

      <!-- 分派建议（简略视图不展示） -->
      <div v-if="fullDetail" class="panel">
        <div class="panel-title-row">
          <h3 class="panel-title"><el-icon><MagicStick /></el-icon>AI 分派建议</h3>
          <span v-if="isDispatcher && suggestion" class="adopt-tag" :class="suggestion.adopted === 1 ? 'ok' : 'pending'">
            {{
              suggestion.adopted === 1
                ? '已采纳'
                : suggestion.rejectReason
                  ? '已驳回'
                  : hasValidSuggestion
                    ? '待确认'
                    : '无效建议'
            }}
          </span>
        </div>

        <!-- AI 建议分派选项：直接在本卡片内完成采纳 / 驳回 / 按建议派单 / 回收后重派 -->
        <div v-if="isDispatcher && hasValidSuggestion" class="suggest-actions">
          <el-button v-if="canAdopt" type="primary" @click="handleAction('ADOPT')">
            采纳 AI 建议并分派
          </el-button>
          <el-button v-if="canReject" type="warning" plain @click="handleAction('REJECT')">
            驳回建议
          </el-button>
          <el-button v-if="canAssign && !canAdopt" type="primary" plain @click="assignSuggested">
            按 AI 建议派单
          </el-button>
          <el-button v-if="canRecall" type="warning" plain @click="handleAction('RECALL')">
            回收订单后重新分派
          </el-button>
          <span class="muted small">{{ suggestionFlowHint }}</span>
        </div>

        <!-- 调度员：建议详情 + 候选评分 -->
        <template v-if="isDispatcher">
          <div v-if="suggestionLoading" class="muted">正在加载建议详情…</div>

          <template v-else-if="suggestion">
            <el-alert
              v-if="!hasValidSuggestion"
              type="info"
              :closable="false"
              show-icon
              title="未生成有效建议，请人工派单"
              :description="suggestion.reason || '可能建议引擎降级，或在岗工程师均已满负荷。'"
              class="mb12"
            />
            <el-alert
              v-if="hasValidSuggestion && lowConfidence"
              type="warning"
              :closable="false"
              show-icon
              title="低置信建议，请重点核对分类与候选工程师后再决定采纳或人工派单。"
              class="mb12"
            />
            <el-alert
              v-if="hasValidSuggestion && suggestionStale"
              type="warning"
              :closable="false"
              show-icon
              title="工单信息在建议生成后已被修改，当前建议可能已过期。"
              description="请核对最新标题、描述和分类后再决定是否采纳；也可以直接人工派单。"
              class="mb12"
            />
            <el-alert
              v-if="hasValidSuggestion && !adoptable"
              type="info"
              :closable="false"
              show-icon
              title="该建议没有给出工程师，无法走「采纳」，请使用「人工派单」。"
              class="mb12"
            />

            <template v-if="hasValidSuggestion">
              <div class="suggest-summary">
                <div class="summary-item">
                  <span class="muted small">建议分类</span>
                  <strong>{{ suggestion.suggestedCategoryName || '—' }}</strong>
                </div>
                <div class="summary-item">
                  <span class="muted small">建议工程师</span>
                  <strong>{{ suggestion.suggestedEngineerName || '—' }}</strong>
                </div>
                <div class="summary-item">
                  <span class="muted small">置信度</span>
                  <strong :class="{ 'text-warning': lowConfidence }">
                    {{ formatConfidence(suggestion.confidence) }}
                  </strong>
                  <el-progress
                    :percentage="Math.max(0, Math.min(100, Math.round(Number(suggestion.confidence || 0) * 100)))"
                    :show-text="false"
                    :stroke-width="6"
                    :color="lowConfidence ? '#e09a3c' : '#00a8a0'"
                    class="summary-bar"
                  />
                </div>
                <div class="summary-item">
                  <span class="muted small">生成时间</span>
                  <span class="small">{{ formatDateTimeFull(suggestion.createdAt) }}</span>
                </div>
              </div>

              <div v-if="suggestion.reason" class="reason-box">
                <span class="muted small">可解释理由</span>
                <p>{{ suggestion.reason }}</p>
              </div>
              <div v-if="suggestion.rejectReason" class="reason-box reject">
                <span class="muted small">驳回原因</span>
                <p>{{ suggestion.rejectReason }}</p>
              </div>
            </template>

            <template v-if="suggestion.candidates?.length">
              <h4 class="sub-title">候选工程师评分</h4>
              <el-table :data="suggestion.candidates" size="small" style="width: 100%">
                <el-table-column label="姓名" prop="name" width="110" fixed>
                  <template #default="{ row }">
                    {{ row.name }}
                    <el-tag
                      v-if="row.engineerId === suggestion.suggestedEngineerId"
                      size="small"
                      type="primary"
                      effect="plain"
                    >AI 推荐</el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="技能" prop="skills" min-width="130" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.skills || '—' }}</template>
                </el-table-column>
                <el-table-column label="负载" width="78" align="center">
                  <template #default="{ row }">
                    <span :class="{ 'text-danger': row.currentLoad >= row.capacity }">
                      {{ row.currentLoad }}/{{ row.capacity }}
                    </span>
                  </template>
                </el-table-column>
                <el-table-column label="在岗" width="72" align="center">
                  <template #default="{ row }">
                    <el-tag size="small" :type="row.onDuty === 1 ? 'success' : 'info'" effect="plain">
                      {{ row.onDuty === 1 ? '在岗' : '离岗' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="技能匹配" width="84" align="center">
                  <template #default="{ row }">{{ formatScore(row.skillMatch) }}</template>
                </el-table-column>
                <el-table-column label="空闲度" width="76" align="center">
                  <template #default="{ row }">{{ formatScore(row.idleRate) }}</template>
                </el-table-column>
                <el-table-column label="历史评分" width="84" align="center">
                  <template #default="{ row }">{{ formatScore(row.historyScore) }}</template>
                </el-table-column>
                <el-table-column label="响应" width="72" align="center">
                  <template #default="{ row }">{{ formatScore(row.responseScore) }}</template>
                </el-table-column>
                <el-table-column label="能力等级" width="84" align="center">
                  <template #default="{ row }">{{ SKILL_LEVEL_META[row.skillLevel]?.label || '—' }}</template>
                </el-table-column>
                <el-table-column label="能力评价" width="84" align="center">
                  <template #default="{ row }">{{ formatScore(row.assessmentScore) }}</template>
                </el-table-column>
                <el-table-column label="综合得分" width="88" align="center">
                  <template #default="{ row }"><strong>{{ formatScore(row.engineerScore) }}</strong></template>
                </el-table-column>
                <el-table-column v-if="canAssign" label="操作" width="92" align="center" fixed="right">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="assignToCandidate(row)">派给 TA</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </template>
          </template>

          <div v-else class="muted">暂无建议记录，可直接人工派单。</div>
        </template>

        <!-- 提交人 / 工程师：详情里自带的建议摘要 -->
        <template v-else>
          <template v-if="latest && (latest.suggestedCategoryId || latest.suggestedEngineerId)">
            <div class="suggest-summary">
              <div class="summary-item">
                <span class="muted small">建议分类</span>
                <strong>{{ latest.suggestedCategoryName || '—' }}</strong>
              </div>
              <div class="summary-item">
                <span class="muted small">建议工程师</span>
                <strong>{{ latest.suggestedEngineerName || '—' }}</strong>
              </div>
              <div class="summary-item">
                <span class="muted small">置信度</span>
                <strong>{{ formatConfidence(latest.confidence) }}</strong>
              </div>
              <div class="summary-item">
                <span class="muted small">状态</span>
                <span>{{ latest.adopted === 1 ? '已采纳' : latest.rejectReason ? '已驳回' : '待确认' }}</span>
              </div>
            </div>
            <div v-if="latest.reason" class="reason-box">
              <span class="muted small">可解释理由</span>
              <p>{{ latest.reason }}</p>
            </div>
            <div v-if="latest.rejectReason" class="reason-box reject">
              <span class="muted small">调度员驳回原因</span>
              <p>{{ latest.rejectReason }}</p>
            </div>
          </template>
          <el-alert
            v-else-if="latest"
            type="info"
            :closable="false"
            show-icon
            title="本次 AI 建议未生成有效结果，由调度员人工派单"
            :description="latest.reason || ''"
            class="mb12"
          />
          <div v-else class="muted">暂无 AI 建议。</div>
        </template>
      </div>

      <!-- 处理记录 / 状态日志（简略视图不展示） -->
      <div v-if="fullDetail" class="panel">
        <el-tabs v-model="activeTab">
          <el-tab-pane :label="`处理记录 (${records.length})`" name="records">
            <div v-if="!records.length" class="empty-block">
              <el-empty description="暂无处理记录" :image-size="70" />
            </div>
            <div v-else class="feed">
              <div v-for="r in records" :key="r.id" class="feed-item">
                <div class="feed-dot" />
                <div class="feed-body">
                  <div class="feed-head">
                    <span class="feed-action">{{ recordActionLabel(r.action) }}</span>
                    <span class="muted small">
                      {{ r.operatorName || '—' }} · {{ formatDateTimeFull(r.createTime) }}
                    </span>
                  </div>
                  <p v-if="r.content" class="feed-content">{{ r.content }}</p>
                </div>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane :label="`状态日志 (${statusLogs.length})`" name="logs">
            <div v-if="!statusLogs.length" class="empty-block">
              <el-empty description="暂无状态日志" :image-size="70" />
            </div>
            <div v-else class="feed">
              <div v-for="l in statusLogs" :key="l.id" class="feed-item">
                <div class="feed-dot" />
                <div class="feed-body">
                  <div class="feed-head">
                    <span class="feed-action">
                      <template v-if="l.fromStatus">{{ statusText(l.fromStatus) }} → </template>
                      {{ statusText(l.toStatus) }}
                    </span>
                    <span class="muted small">
                      {{ l.operatorName || '系统' }}（{{ ROLE_LABEL[l.operatorRole] || l.operatorRole || '系统' }}）·
                      {{ formatDateTimeFull(l.createTime) }}
                    </span>
                  </div>
                  <p v-if="l.remark" class="feed-content">{{ l.remark }}</p>
                </div>
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>
    </template>

    <div v-else-if="!loading" class="panel">
      <el-empty description="工单不存在或无权查看" />
    </div>

    <!-- 操作弹窗 -->
    <el-dialog v-model="dialog.visible" :title="currentDialogMeta.title" width="560px" destroy-on-close>
      <p class="dialog-tip">{{ currentDialogMeta.tip }}</p>

      <template v-if="dialog.action === 'ASSIGN'">
        <div v-if="dialog.loadingOptions" class="muted">正在加载工程师…</div>
        <el-radio-group v-else v-model="dialog.targetUserId" class="assign-list">
          <el-radio v-for="opt in dialog.options" :key="opt.userId" :value="opt.userId" border class="assign-item">
            <div class="assign-name">
              {{ opt.name }}
              <el-tag v-if="opt.aiRecommended" size="small" type="primary" effect="plain">AI 建议分派</el-tag>
              <span class="muted small">{{ opt.groupName || '' }}</span>
              <span class="muted small">负载 {{ opt.currentLoad }}/{{ opt.capacity }}</span>
            </div>
            <div class="muted small">技能：{{ opt.skills || '—' }}</div>
          </el-radio>
        </el-radio-group>
        <el-empty
          v-if="!dialog.loadingOptions && !dialog.options.length"
          description="暂无可用工程师"
          :image-size="60"
        />
      </template>

      <el-input
        v-else
        v-model="dialog.text"
        type="textarea"
        :rows="4"
        :maxlength="currentDialogMeta.maxLength"
        show-word-limit
        :placeholder="currentDialogMeta.placeholder"
      />

      <div v-if="dialog.action === 'SUBMIT_RESULT'" class="result-upload">
        <div class="upload-label">现场图片（可选）</div>
        <el-upload
          v-model:file-list="dialog.files"
          action="#"
          :auto-upload="false"
          :multiple="true"
          accept="image/*"
          list-type="picture-card"
          :limit="6"
          :on-exceed="handleResultUploadExceed"
        >
          <el-icon><Plus /></el-icon>
        </el-upload>
        <div class="muted small">可选择多张现场图片，单张不超过 10MB；提交处理结果后上传。</div>
      </div>

      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="dialog.submitting" @click="submitDialog">确认</el-button>
      </template>
    </el-dialog>

    <!-- 验收通过 + 评分 -->
    <el-dialog v-model="rateDialog.visible" title="验收通过 · 给工程师评分" width="420px" destroy-on-close>
      <p class="dialog-tip">确认验收后工单关闭；你的评分会写回工程师档案的历史平均评分，并影响后续 AI 候选排序。</p>
      <div class="rate-row">
        <span>服务评分</span>
        <el-rate v-model="rateDialog.score" :max="5" show-score score-template="{value} 分" />
      </div>
      <template #footer>
        <el-button @click="rateDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="rateDialog.submitting" @click="submitRate">确认验收</el-button>
      </template>
    </el-dialog>

    <!-- 调度员编辑工单基础信息 -->
    <el-dialog v-model="editDialog.visible" title="编辑工单信息" width="620px" destroy-on-close>
      <p class="dialog-tip">
        仅调度员可编辑。保存后更新工单基础信息并写入「操作留痕」；不会改变工单状态、提交人和处理人。
      </p>
      <el-form label-position="top" @submit.prevent>
        <el-form-item label="工单标题" required>
          <el-input v-model="editDialog.form.title" maxlength="100" show-word-limit placeholder="请输入工单标题" />
        </el-form-item>
        <el-form-item label="问题描述" required>
          <el-input
            v-model="editDialog.form.description"
            type="textarea"
            :autosize="{ minRows: 4, maxRows: 9 }"
            placeholder="请输入问题描述"
          />
        </el-form-item>
        <el-form-item label="地点" required>
          <el-input v-model="editDialog.form.location" maxlength="100" show-word-limit placeholder="请输入地点" />
        </el-form-item>
        <div class="edit-info-grid">
          <el-form-item label="工单分类" required>
            <el-select
              v-model="editDialog.form.categoryId"
              :loading="editDialog.loadingCategories"
              placeholder="请选择工单分类"
              style="width: 100%"
            >
              <el-option
                v-for="c in editDialog.categories"
                :key="c.id"
                :label="c.enabled === 0 ? `${c.name}（已停用）` : c.name"
                :value="c.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="优先级" required>
            <el-radio-group v-model="editDialog.form.priority">
              <el-radio-button v-for="p in PRIORITY_OPTIONS" :key="p.value" :value="p.value">
                {{ p.label }}
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="editDialog.submitting" @click="submitEditInfo">保存修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.detail-head-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.detail-no {
  font-size: 12.5px;
  color: var(--t-dim);
  margin-bottom: 3px;
}

.detail-title {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  color: var(--t-main);
  line-height: 1.35;
}

.detail-head-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.rework-tag {
  display: inline-block;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  color: #b91c1c;
  background: #fee2e2;
}

.action-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 18px;
  background: linear-gradient(90deg, color-mix(in srgb, var(--c-primary) 9%, #ffffff), #ffffff 70%);
  border-color: color-mix(in srgb, var(--c-primary) 28%, #ffffff);
}

.action-hint {
  font-size: 13px;
  color: var(--c-primary-2);
  font-weight: 600;
}

.action-buttons {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.kv-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px 20px;
}

.kv {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.k {
  font-size: 12px;
  color: var(--t-dim);
}

.v {
  font-size: 13.5px;
  color: var(--t-main);
  font-weight: 500;
  word-break: break-word;
}

.desc-block {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px dashed var(--line-strong);
}

.desc-text {
  margin: 8px 0 0;
  font-size: 14px;
  line-height: 1.8;
  color: #3d4a57;
  white-space: pre-wrap;
  word-break: break-word;
}

.adopt-tag {
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.adopt-tag.ok {
  color: #047857;
  background: #d1fae5;
}

.adopt-tag.pending {
  color: #64748b;
  background: #f1f5f9;
}

.suggest-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-elevate, #f8fafb);
  border: 1px solid var(--el-border-color-lighter, #e3ebe9);
}

.suggest-actions .el-button + .el-button {
  margin-left: 0;
}

.suggest-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.summary-item {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 11px 14px;
  border-radius: 10px;
  background: #f8fafb;
  border: 1px solid var(--line);
  min-width: 0;
}

.summary-item strong {
  font-size: 15px;
  color: var(--t-main);
  word-break: break-word;
}

.summary-bar {
  margin-top: 2px;
}

.reason-box {
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8fafb;
  border-left: 3px solid var(--c-primary);
  margin-bottom: 12px;
}

.reason-box.reject {
  border-left-color: #e09a3c;
  background: #fffbf5;
}

.reason-box p {
  margin: 4px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: #3d4a57;
  word-break: break-word;
}

.sub-title {
  margin: 14px 0 8px;
  font-size: 13.5px;
  font-weight: 600;
  color: #3d4a57;
}

.feed {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 4px 0 6px;
}

.feed-item {
  position: relative;
  display: flex;
  gap: 14px;
  padding: 10px 0 10px 4px;
}

.feed-item::before {
  content: '';
  position: absolute;
  left: 8.5px;
  top: 26px;
  bottom: -8px;
  width: 1px;
  background: var(--line-strong);
}

.feed-item:last-child::before {
  display: none;
}

.feed-dot {
  width: 10px;
  height: 10px;
  margin-top: 6px;
  border-radius: 50%;
  background: var(--c-primary);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--c-primary) 16%, #ffffff);
  flex-shrink: 0;
  margin-left: 4px;
}

.feed-body {
  flex: 1;
  min-width: 0;
}

.feed-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.feed-action {
  font-weight: 600;
  font-size: 13.5px;
  color: var(--t-main);
}

.feed-content {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--t-sub);
  white-space: pre-wrap;
  word-break: break-word;
  background: #f8fafb;
  padding: 8px 12px;
  border-radius: 8px;
}

.dialog-tip {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--t-sub);
  line-height: 1.7;
}

.result-upload {
  margin-top: 14px;
}

.result-upload .upload-label {
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 600;
}

.result-upload .muted {
  margin-top: 6px;
}

.assign-list {
  display: flex;
  flex-direction: column;
  gap: 0;
  width: 100%;
}

.assign-item {
  width: 100%;
  height: auto;
  margin-right: 0 !important;
  margin-bottom: 10px;
  padding: 10px 14px;
  align-items: flex-start;
  border-radius: 10px;
}

.assign-item:last-child {
  margin-bottom: 0;
}

.assign-item :deep(.el-radio__label) {
  white-space: normal;
  line-height: 1.5;
  width: 100%;
}

.assign-name {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-weight: 700;
  font-size: 14px;
  color: var(--t-main);
  margin-bottom: 3px;
}

.attach-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 12px;
}

.attach-item {
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 8px;
  background: #fff;
}

.attach-thumb,
.attach-file {
  width: 100%;
  height: 96px;
  border-radius: 6px;
  display: grid;
  place-items: center;
  background: #f1f5f9;
  color: #94a3b8;
}

.attach-name {
  margin-top: 8px;
  font-size: 12px;
  color: var(--t-main);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.attach-ops {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 4px;
  font-size: 12px;
}

.attach-ops a {
  color: var(--c-primary);
  text-decoration: none;
}

.rate-row {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 14px;
  color: var(--t-main);
}

.restricted-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border: 1px solid #f0d2a4;
  border-radius: 999px;
  color: #9c651b;
  background: #fff7e8;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.restricted-banner {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 16px;
  border: 1px solid #f1d9ad;
  border-left: 4px solid #e09a3c;
  border-radius: 12px;
  background: linear-gradient(135deg, #fffaf1 0%, #fffdf8 100%);
  box-shadow: 0 6px 16px rgba(91, 58, 11, 0.045);
}

.restricted-banner-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 10px;
  color: #b8751c;
  background: #ffefd3;
}

.restricted-banner-icon .el-icon {
  font-size: 18px;
}

.restricted-banner-copy {
  flex: 1;
  min-width: 0;
}

.restricted-banner-title {
  margin-top: 2px;
  color: #6d4a17;
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.2px;
}

.restricted-banner p {
  margin: 5px 0 0;
  color: #866b45;
  font-size: 12.5px;
  line-height: 1.75;
}

.restricted-banner-tag {
  flex-shrink: 0;
  margin-top: 2px;
  padding: 2px 7px;
  border-radius: 5px;
  color: #a16b20;
  background: #fff1d8;
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.8px;
}

.action-bar-invalid {
  border-color: #f0d5a9;
  background: linear-gradient(90deg, #fff9ee 0%, #ffffff 78%);
}

.action-bar-invalid .action-hint {
  color: #8a651f;
}

.state-reject-alert {
  border: 1px solid #f0c8c5;
}

.edit-info-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 16px;
}

@media (max-width: 900px) {
  .kv-grid,
  .suggest-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
