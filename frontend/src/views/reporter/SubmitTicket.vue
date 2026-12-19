<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { EditPen, Location, MagicStick, Promotion, Refresh, Upload } from '@element-plus/icons-vue'
import { getCategories } from '@/api/master'
import { previewSuggestion } from '@/api/tickets'
import { newRequestId, submitTicket } from '@/api/ticketWrite'
import { uploadAttachment } from '@/api/attachments'
import { PRIORITY_OPTIONS } from '@/constants/dict'
import { formatConfidence, formatScore } from '@/utils/format'

const router = useRouter()

const formRef = ref()
// 提交前暂存的附件；提交成功后拿到工单 id 再逐个上传
const uploadFiles = ref([])
const form = reactive({
  title: '',
  description: '',
  location: '',
  categoryId: null,
  priority: 2,
})

const rules = {
  title: [
    { required: true, message: '请填写工单标题', trigger: 'blur' },
    { max: 100, message: '标题不能超过 100 个字符', trigger: 'blur' },
  ],
  description: [
    { required: true, message: '请填写问题描述', trigger: 'blur' },
    { max: 3000, message: '描述不能超过 3000 个字符', trigger: 'blur' },
  ],
  location: [
    { required: true, message: '请填写地点', trigger: 'blur' },
    { max: 100, message: '地点不能超过 100 个字符', trigger: 'blur' },
  ],
  categoryId: [{ required: true, message: '请选择工单分类', trigger: 'change' }],
  priority: [{ required: true, message: '请选择优先级', trigger: 'change' }],
}

const categories = ref([])
const categoriesLoading = ref(false)
const previewLoading = ref(false)
const preview = ref(null)
const previewPending = ref(false)
// 记录当前预览是基于哪一版标题/描述算出来的；用户改字后到自动刷新完成前标记为待更新
const previewSource = reactive({ title: '', description: '' })
const previewStale = computed(() => {
  if (!preview.value) return false
  return previewPending.value
    || previewSource.title !== form.title.trim()
    || previewSource.description !== form.description.trim()
})
const submitting = ref(false)

// 标题/描述变化后自动生成 AI 建议预览（只计算、不落库），无需手动点击
const AUTO_PREVIEW_DELAY = 600
let previewTimer = null
let previewSeq = 0

async function runPreview(title, description) {
  const seq = ++previewSeq
  previewLoading.value = true
  try {
    const data = await previewSuggestion({ title, description })
    if (seq !== previewSeq) return // 已有更新输入，丢弃旧响应
    preview.value = data
    previewSource.title = title
    previewSource.description = description
  } catch (e) {
    /* 已由拦截器提示；自动预览失败不阻塞提交 */
  } finally {
    if (seq === previewSeq) previewLoading.value = false
  }
}

function scheduleAutoPreview() {
  const title = form.title.trim()
  const description = form.description.trim()
  clearTimeout(previewTimer)
  if (!title || !description) {
    previewPending.value = false
    previewSeq++
    preview.value = null
    previewLoading.value = false
    return
  }
  previewPending.value = true
  previewTimer = setTimeout(() => {
    previewPending.value = false
    runPreview(title, description)
  }, AUTO_PREVIEW_DELAY)
}

watch([() => form.title, () => form.description], scheduleAutoPreview)

// 幂等键：同一次提交重试不换；提交成功后重置
let requestId = newRequestId()

onMounted(async () => {
  categoriesLoading.value = true
  try {
    const data = await getCategories({ pageNum: 1, pageSize: 50, enabled: 1 })
    categories.value = data?.list || []
  } catch (e) {
    categories.value = []
  } finally {
    categoriesLoading.value = false
  }
})

async function handlePreview() {
  if (!formRef.value) return
  try {
    await formRef.value.validateField(['title', 'description'])
  } catch (e) {
    return
  }
  clearTimeout(previewTimer)
  previewPending.value = false
  await runPreview(form.title.trim(), form.description.trim())
}

function applyCategory() {
  if (previewStale.value) {
    ElMessage.warning('AI 建议正在根据最新内容自动更新，请稍候再套用')
    return
  }
  if (!preview.value?.suggestedCategoryId) return
  const exists = categories.value.some((c) => c.id === preview.value.suggestedCategoryId)
  if (!exists) {
    ElMessage.warning('建议分类不在启用列表中，无法套用')
    return
  }
  form.categoryId = preview.value.suggestedCategoryId
  ElMessage.success(`已选择分类「${preview.value.suggestedCategoryName}」`)
}

async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  submitting.value = true
  try {
    // 后端提交时同步自动生成 AI 建议（SUBMITTED → AI_SUGGESTED），并返回新建工单 id
    const ticketId = await submitTicket({
      requestId,
      title: form.title.trim(),
      description: form.description.trim(),
      location: form.location.trim(),
      categoryId: form.categoryId,
      priority: form.priority,
    })
    ElMessage.success('工单提交成功，系统已自动生成 AI 分派建议')
    // 附件随工单提交后上传（后端按工单归属校验）
    for (const f of uploadFiles.value) {
      if (!f.raw) continue
      try {
        await uploadAttachment(ticketId, f.raw)
      } catch (e) {
        /* 单个附件失败不阻断跳转，错误已由拦截器提示 */
      }
    }
    uploadFiles.value = []
    // 成功后重置表单与幂等键
    formRef.value.resetFields()
    form.location = ''
    preview.value = null
    previewSource.title = ''
    previewSource.description = ''
    requestId = newRequestId()
    clearTimeout(previewTimer)
    router.push(`/tickets/${ticketId}`)
  } catch (e) {
    // 失败时保留 requestId：网络重试仍命中同一幂等键
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">提交工单</h1>
        <p class="page-subtitle">
          填写标题和描述后自动生成 AI 分派建议预览；提交时系统自动正式生成建议并进入调度员确认环节。
        </p>
      </div>
      <el-tag effect="plain" round>REPORTER · 提交人</el-tag>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="14">
        <div class="panel">
          <h3 class="panel-title"><el-icon><EditPen /></el-icon>工单信息</h3>
          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large">
            <el-form-item label="标题" prop="title">
              <el-input
                v-model="form.title"
                maxlength="100"
                show-word-limit
                placeholder="例如：图书馆三楼自习区空调不制冷"
              />
            </el-form-item>

            <el-form-item label="问题描述" prop="description">
              <el-input
                v-model="form.description"
                type="textarea"
                :rows="5"
                maxlength="3000"
                show-word-limit
                placeholder="描述现象、影响范围、出现时间等，AI 建议会根据标题和描述的关键词匹配分类与工程师"
              />
            </el-form-item>

            <el-row :gutter="16">
              <el-col :xs="24" :sm="12">
                <el-form-item label="地点" prop="location">
                  <el-input
                    v-model="form.location"
                    maxlength="100"
                    placeholder="例如：图书馆 3 楼东侧"
                    :prefix-icon="Location"
                  />
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="12">
                <el-form-item label="工单分类" prop="categoryId">
                  <el-select
                    v-model="form.categoryId"
                    placeholder="请选择分类"
                    :loading="categoriesLoading"
                    style="width: 100%"
                  >
                    <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id">
                      <span>{{ c.name }}</span>
                      <span class="opt-meta">{{ c.defaultGroup }}</span>
                    </el-option>
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <el-form-item label="优先级" prop="priority">
              <el-radio-group v-model="form.priority">
                <el-radio-button v-for="p in PRIORITY_OPTIONS" :key="p.value" :value="p.value">
                  {{ p.label }}
                </el-radio-button>
              </el-radio-group>
            </el-form-item>

            <el-form-item label="现场照片 / 附件（选填）">
              <el-upload
                v-model:file-list="uploadFiles"
                :auto-upload="false"
                :limit="5"
                accept="image/*,.pdf,.doc,.docx,.txt"
                multiple
              >
                <el-button :icon="Upload">选择文件</el-button>
                <template #tip>
                  <div class="el-upload__tip">最多 5 个，单个不超过 10MB；提交工单后自动上传，可在工单详情页查看。</div>
                </template>
              </el-upload>
            </el-form-item>

            <div class="form-actions">
              <el-button :icon="MagicStick" :loading="previewLoading" @click="handlePreview">
                重新计算建议
              </el-button>
              <el-button type="primary" :icon="Promotion" :loading="submitting" @click="handleSubmit">
                提交工单
              </el-button>
            </div>
          </el-form>
        </div>
      </el-col>

      <el-col :xs="24" :lg="10">
        <div class="panel preview-panel" v-loading="previewLoading">
          <h3 class="panel-title"><el-icon><MagicStick /></el-icon>AI 分派建议预览</h3>

          <div v-if="!preview && !previewLoading" class="preview-empty">
            <div class="preview-empty-icon"><el-icon :size="28"><MagicStick /></el-icon></div>
            <p>填写标题和描述后自动生成 AI 建议预览</p>
            <span>预览只做计算，不落库，也不会自动替你选择分类。</span>
          </div>

          <div v-else-if="previewLoading" class="preview-empty">
            <el-icon class="is-loading" :size="26"><Refresh /></el-icon>
            <p>正在计算建议…</p>
          </div>

          <template v-else>
            <el-alert
              v-if="previewStale"
              title="内容已修改，AI 建议正在自动更新…"
              type="warning"
              :closable="false"
              show-icon
              class="mb12"
            />
            <el-alert
              v-if="preview.lowConfidence"
              title="低置信建议，请重点核对后提交"
              type="warning"
              :closable="false"
              show-icon
              class="mb12"
            />
            <el-alert
              v-if="!preview.suggestedCategoryId && !preview.suggestedEngineerId"
              title="未匹配到有效建议，请手动选择分类"
              type="info"
              :closable="false"
              show-icon
              class="mb12"
            />

            <div class="confidence-row">
              <div>
                <div class="muted small">综合置信度</div>
                <div class="confidence-num" :class="{ 'text-warning': preview.lowConfidence }">
                  {{ formatConfidence(preview.confidence) }}
                </div>
              </div>
              <el-progress
                :percentage="Math.max(0, Math.min(100, Math.round((Number(preview.confidence) || 0) * 100)))"
                :show-text="false"
                :stroke-width="10"
                :color="preview.lowConfidence ? '#e09a3c' : '#00a8a0'"
                class="confidence-bar"
              />
            </div>

            <div class="suggest-grid">
              <div class="suggest-box">
                <div class="muted small">建议分类</div>
                <div class="suggest-value">{{ preview.suggestedCategoryName || '—' }}</div>
                <el-button
                  v-if="preview.suggestedCategoryId"
                  size="small"
                  type="primary"
                  plain
                  :disabled="previewStale"
                  @click="applyCategory"
                >
                  采用为工单分类
                </el-button>
                <span v-else class="muted small">无匹配分类</span>
              </div>
              <div class="suggest-box">
                <div class="muted small">建议工程师</div>
                <div class="suggest-value">{{ preview.suggestedEngineerName || '—' }}</div>
                <div class="muted small">工程师得分 {{ formatScore(preview.engineerScore) }}</div>
              </div>
            </div>

            <div v-if="preview.matchedKeywords?.length" class="kw-row">
              <span class="muted small">命中关键词</span>
              <el-tag v-for="k in preview.matchedKeywords" :key="k" size="small" effect="plain" round>
                {{ k }}
              </el-tag>
            </div>

            <div v-if="preview.reason" class="reason-box">
              <span class="muted small">可解释理由</span>
              <p>{{ preview.reason }}</p>
            </div>

            <el-collapse v-if="preview.candidates?.length" class="cand-collapse">
              <el-collapse-item :title="`候选工程师（${preview.candidates.length}）`" name="cand">
                <div v-for="c in preview.candidates" :key="c.engineerId" class="cand-item">
                  <div class="cand-head">
                    <strong>{{ c.name }}</strong>
                    <span class="muted small">负载 {{ c.currentLoad }}/{{ c.capacity }}</span>
                  </div>
                  <div class="muted small">
                    技能匹配 {{ formatScore(c.skillMatch) }} · 空闲度 {{ formatScore(c.idleRate) }} ·
                    历史评分 {{ formatScore(c.historyScore) }} · 响应 {{ formatScore(c.responseScore) }} ·
                    综合 {{ formatScore(c.engineerScore) }}
                  </div>
                </div>
              </el-collapse-item>
            </el-collapse>

            <div class="preview-note">建议由规则引擎计算；提交后仍需调度员确认或人工派单，不会自动派单。</div>
          </template>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.form-actions {
  display: flex;
  gap: 12px;
  margin-top: 6px;
}

.preview-panel {
  min-height: 380px;
}

.preview-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 42px 20px;
  color: var(--g01-text-secondary);
  gap: 8px;
}

.preview-empty p {
  margin: 4px 0 0;
  font-size: 14px;
  color: #475569;
}

.preview-empty span {
  font-size: 12px;
  color: #94a3b8;
}

.preview-empty-icon {
  width: 58px;
  height: 58px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--c-primary);
  background: color-mix(in srgb, var(--c-primary) 9%, #ffffff);
  margin-bottom: 4px;
}

.confidence-row {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-bottom: 16px;
}

.confidence-num {
  font-size: 24px;
  font-weight: 800;
  color: var(--c-primary-2);
  line-height: 1.2;
}

.confidence-bar {
  flex: 1;
}

.suggest-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-bottom: 12px;
}

.suggest-box {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: flex-start;
  padding: 12px 14px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}

.suggest-value {
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
}

.kw-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.reason-box {
  padding: 10px 12px;
  border-radius: 10px;
  background: #f7fafb;
  border-left: 3px solid var(--c-primary);
  margin-bottom: 12px;
}

.reason-box p {
  margin: 4px 0 0;
  font-size: 13px;
  line-height: 1.65;
  color: #334155;
  word-break: break-word;
}

.cand-collapse {
  margin-top: 4px;
  border-radius: 10px;
  overflow: hidden;
  border: 1px solid #e2e8f0;
}

.cand-collapse :deep(.el-collapse-item__header) {
  padding: 0 12px;
  height: 40px;
  font-size: 13px;
  border-bottom: none;
}

.cand-collapse :deep(.el-collapse-item__wrap) {
  border-bottom: none;
}

.cand-collapse :deep(.el-collapse-item__content) {
  padding: 0 12px 12px;
}

.cand-item {
  padding: 8px 0;
  border-top: 1px dashed #e2e8f0;
}

.cand-item:first-child {
  border-top: none;
}

.cand-head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 3px;
  font-size: 13px;
}

.preview-note {
  margin-top: 12px;
  font-size: 12px;
  color: #94a3b8;
  line-height: 1.6;
}
</style>