<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  createCategory,
  deleteCategory,
  getCategories,
  getEngineers,
  updateCapacity,
  updateCategory,
  updateDuty,
} from '@/api/master'
import { formatDateTime } from '@/utils/format'

const activeTab = ref('category')

/* ---------------- 工单分类 ---------------- */
const catLoading = ref(false)
const catList = ref([])
const catTotal = ref(0)
const catQuery = reactive({ keyword: '', pageNum: 1, pageSize: 10 })

const catDialog = reactive({ visible: false, mode: 'create', id: null, submitting: false })
const catFormRef = ref()
const catForm = reactive({
  code: '',
  name: '',
  defaultGroup: '',
  slaHours: 24,
  keywords: '',
  sortNo: 0,
  enabled: 1,
})
const catRules = {
  code: [
    { required: true, message: '请输入分类编码', trigger: 'blur' },
    {
      pattern: /^[A-Z][A-Z0-9_]*$/,
      message: '需大写字母开头，只含大写字母、数字、下划线',
      trigger: 'blur',
    },
    { min: 2, max: 30, message: '长度需在 2-30 之间', trigger: 'blur' },
  ],
  name: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { max: 50, message: '不能超过 50 个字符', trigger: 'blur' },
  ],
  defaultGroup: [{ max: 50, message: '不能超过 50 个字符', trigger: 'blur' }],
  slaHours: [{ required: true, message: '请输入 SLA 小时数', trigger: 'change' }],
  keywords: [{ max: 255, message: '不能超过 255 个字符', trigger: 'blur' }],
}

async function fetchCategories() {
  catLoading.value = true
  try {
    const params = { pageNum: catQuery.pageNum, pageSize: catQuery.pageSize }
    if (catQuery.keyword.trim()) params.keyword = catQuery.keyword.trim()
    const data = await getCategories(params)
    catList.value = data?.list || []
    catTotal.value = Number(data?.total || 0)
  } catch (e) {
    catList.value = []
    catTotal.value = 0
  } finally {
    catLoading.value = false
  }
}

function searchCategories() {
  catQuery.pageNum = 1
  fetchCategories()
}

function resetCategories() {
  catQuery.keyword = ''
  catQuery.pageNum = 1
  fetchCategories()
}

function catSizeChange() {
  catQuery.pageNum = 1
  fetchCategories()
}

function openCreateCategory() {
  catDialog.mode = 'create'
  catDialog.id = null
  Object.assign(catForm, {
    code: '',
    name: '',
    defaultGroup: '',
    slaHours: 24,
    keywords: '',
    sortNo: 0,
    enabled: 1,
  })
  catDialog.visible = true
  nextTick(() => catFormRef.value?.clearValidate())
}

function openEditCategory(row) {
  catDialog.mode = 'edit'
  catDialog.id = row.id
  Object.assign(catForm, {
    code: row.code || '',
    name: row.name || '',
    defaultGroup: row.defaultGroup || '',
    slaHours: Number(row.slaHours ?? 24),
    keywords: row.keywords || '',
    sortNo: Number(row.sortNo ?? 0),
    enabled: Number(row.enabled ?? 1),
  })
  catDialog.visible = true
  nextTick(() => catFormRef.value?.clearValidate())
}

async function submitCategory() {
  if (!catFormRef.value) return
  try {
    await catFormRef.value.validate()
  } catch (e) {
    return
  }
  catDialog.submitting = true
  try {
    const payload = {
      code: catForm.code.trim(),
      name: catForm.name.trim(),
      defaultGroup: catForm.defaultGroup.trim() || undefined,
      slaHours: Number(catForm.slaHours),
      keywords: catForm.keywords.trim(),
      sortNo: Number(catForm.sortNo || 0),
      enabled: Number(catForm.enabled),
    }
    if (catDialog.mode === 'create') {
      await createCategory(payload)
      ElMessage.success('分类已新增')
    } else {
      await updateCategory(catDialog.id, payload)
      ElMessage.success('分类已更新')
    }
    catDialog.visible = false
    fetchCategories()
  } catch (e) {
    /* 已由拦截器提示 */
  } finally {
    catDialog.submitting = false
  }
}

async function removeCategory(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除分类「${row.name}」吗？如果已被工单引用，数据库外键会拒绝删除。`,
      '删除分类',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await deleteCategory(row.id)
    ElMessage.success('分类已删除')
    fetchCategories()
  } catch (e) {
    /* 已由拦截器提示 */
  }
}

/* ---------------- 工程师档案 ---------------- */
const engLoading = ref(false)
const engList = ref([])
const engTotal = ref(0)
const engQuery = reactive({ keyword: '', onDuty: null, pageNum: 1, pageSize: 10 })

const capDialog = reactive({ visible: false, submitting: false, row: null, capacity: 5 })

async function fetchEngineers() {
  engLoading.value = true
  try {
    const params = { pageNum: engQuery.pageNum, pageSize: engQuery.pageSize }
    if (engQuery.keyword.trim()) params.keyword = engQuery.keyword.trim()
    if (engQuery.onDuty !== null && engQuery.onDuty !== '') params.onDuty = engQuery.onDuty
    const data = await getEngineers(params)
    engList.value = data?.list || []
    engTotal.value = Number(data?.total || 0)
  } catch (e) {
    engList.value = []
    engTotal.value = 0
  } finally {
    engLoading.value = false
  }
}

function searchEngineers() {
  engQuery.pageNum = 1
  fetchEngineers()
}

function resetEngineers() {
  engQuery.keyword = ''
  engQuery.onDuty = null
  engQuery.pageNum = 1
  fetchEngineers()
}

function engSizeChange() {
  engQuery.pageNum = 1
  fetchEngineers()
}

async function toggleDuty(row, val) {
  const target = val ? 1 : 0
  try {
    await updateDuty(row.id, target)
    row.onDuty = target
    ElMessage.success(target === 1 ? `${row.name} 已设为在岗` : `${row.name} 已设为离岗（不再进入候选池）`)
  } catch (e) {
    /* 保持原状态 */
  }
}

function openCapacity(row) {
  capDialog.row = row
  capDialog.capacity = Number(row.capacity || 1)
  capDialog.visible = true
}

async function submitCapacity() {
  if (!capDialog.row) return
  if (Number(capDialog.capacity) < Number(capDialog.row.currentLoad || 0)) {
    ElMessage.warning('容量不能低于当前负载')
    return
  }
  capDialog.submitting = true
  try {
    await updateCapacity(capDialog.row.id, Number(capDialog.capacity))
    ElMessage.success('处理容量已更新')
    capDialog.visible = false
    fetchEngineers()
  } catch (e) {
    /* 已由拦截器提示 */
  } finally {
    capDialog.submitting = false
  }
}

function handleTabChange(name) {
  if (name === 'engineer' && !engList.value.length) fetchEngineers()
}

onMounted(() => {
  fetchCategories()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">主数据</h1>
        <p class="page-subtitle">工单分类与工程师档案维护（仅调度员）；分类关键词与工程师技能直接影响建议引擎</p>
      </div>
    </div>

    <div class="panel">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <!-- 分类 -->
        <el-tab-pane label="工单分类" name="category">
          <div class="filter-bar toolbar">
            <el-input
              v-model="catQuery.keyword"
              placeholder="分类名称 / 编码"
              clearable
              style="width: 240px"
              :prefix-icon="Search"
              @keyup.enter="searchCategories"
            />
            <el-button type="primary" :icon="Search" @click="searchCategories">查询</el-button>
            <el-button :icon="Refresh" @click="resetCategories">重置</el-button>
            <div class="spacer" />
            <el-button type="primary" :icon="Plus" @click="openCreateCategory">新增分类</el-button>
          </div>

          <el-table v-loading="catLoading" :data="catList" stripe style="width: 100%">
            <el-table-column label="编码" prop="code" width="110">
              <template #default="{ row }"><span class="mono">{{ row.code }}</span></template>
            </el-table-column>
            <el-table-column label="分类名称" prop="name" width="130" />
            <el-table-column label="默认处理组" prop="defaultGroup" width="110">
              <template #default="{ row }">{{ row.defaultGroup || '—' }}</template>
            </el-table-column>
            <el-table-column label="SLA" prop="slaHours" width="86" align="center">
              <template #default="{ row }">{{ row.slaHours }} 小时</template>
            </el-table-column>
            <el-table-column label="匹配关键词" prop="keywords" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">{{ row.keywords || '—' }}</template>
            </el-table-column>
            <el-table-column label="排序" prop="sortNo" width="70" align="center" />
            <el-table-column label="状态" width="86" align="center">
              <template #default="{ row }">
                <el-tag :type="row.enabled === 1 ? 'success' : 'info'" size="small" effect="plain">
                  {{ row.enabled === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="130" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openEditCategory(row)">编辑</el-button>
                <el-button link type="danger" @click="removeCategory(row)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty><el-empty description="暂无分类" :image-size="70" /></template>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="catQuery.pageNum"
              v-model:page-size="catQuery.pageSize"
              :total="catTotal"
              :page-sizes="[10, 20, 50]"
              layout="total, sizes, prev, pager, next"
              background
              @size-change="catSizeChange"
              @current-change="fetchCategories"
            />
          </div>
        </el-tab-pane>

        <!-- 工程师 -->
        <el-tab-pane label="工程师档案" name="engineer">
          <div class="filter-bar toolbar">
            <el-input
              v-model="engQuery.keyword"
              placeholder="姓名 / 技能 / 班组"
              clearable
              style="width: 220px"
              :prefix-icon="Search"
              @keyup.enter="searchEngineers"
            />
            <el-select v-model="engQuery.onDuty" placeholder="在岗状态" clearable style="width: 130px">
              <el-option label="在岗" :value="1" />
              <el-option label="离岗" :value="0" />
            </el-select>
            <el-button type="primary" :icon="Search" @click="searchEngineers">查询</el-button>
            <el-button :icon="Refresh" @click="resetEngineers">重置</el-button>
          </div>

          <el-table v-loading="engLoading" :data="engList" stripe style="width: 100%">
            <el-table-column label="姓名" prop="name" width="90" />
            <el-table-column label="班组" prop="groupName" width="100">
              <template #default="{ row }">{{ row.groupName || '—' }}</template>
            </el-table-column>
            <el-table-column label="技能" prop="skills" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.skills || '—' }}</template>
            </el-table-column>
            <el-table-column label="负载 / 容量" width="190">
              <template #default="{ row }">
                <div class="load-cell">
                  <el-progress
                    :percentage="row.capacity ? Math.min(100, Math.round((row.currentLoad / row.capacity) * 100)) : 0"
                    :show-text="false"
                    :stroke-width="8"
                    :color="row.currentLoad >= row.capacity ? '#e5645f' : '#00a8a0'"
                    class="load-bar"
                  />
                  <span class="small">{{ row.currentLoad }}/{{ row.capacity }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="在岗" width="86" align="center">
              <template #default="{ row }">
                <el-switch
                  :model-value="row.onDuty === 1"
                  inline-prompt
                  active-text="在"
                  inactive-text="离"
                  @change="(val) => toggleDuty(row, val)"
                />
              </template>
            </el-table-column>
            <el-table-column label="平均评分" prop="avgScore" width="96" align="center">
              <template #default="{ row }">{{ Number(row.avgScore ?? 0).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column label="建档时间" width="150">
              <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openCapacity(row)">调整容量</el-button>
              </template>
            </el-table-column>
            <template #empty><el-empty description="暂无工程师" :image-size="70" /></template>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="engQuery.pageNum"
              v-model:page-size="engQuery.pageSize"
              :total="engTotal"
              :page-sizes="[10, 20, 50]"
              layout="total, sizes, prev, pager, next"
              background
              @size-change="engSizeChange"
              @current-change="fetchEngineers"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 分类新增/编辑 -->
    <el-dialog
      v-model="catDialog.visible"
      :title="catDialog.mode === 'create' ? '新增分类' : '编辑分类'"
      width="520px"
      destroy-on-close
    >
      <el-form ref="catFormRef" :model="catForm" :rules="catRules" label-width="96px">
        <el-form-item label="分类编码" prop="code">
          <el-input v-model="catForm.code" placeholder="大写字母开头，如 AC、NET" maxlength="30" />
        </el-form-item>
        <el-form-item label="分类名称" prop="name">
          <el-input v-model="catForm.name" placeholder="如 空调制冷" maxlength="50" />
        </el-form-item>
        <el-form-item label="默认处理组" prop="defaultGroup">
          <el-input v-model="catForm.defaultGroup" placeholder="如 制冷组" maxlength="50" />
        </el-form-item>
        <el-form-item label="SLA 小时数" prop="slaHours">
          <el-input-number v-model="catForm.slaHours" :min="1" :max="720" :step="1" />
        </el-form-item>
        <el-form-item label="匹配关键词" prop="keywords">
          <el-input v-model="catForm.keywords" placeholder="逗号分隔，如 空调,不制冷,漏水" maxlength="255" />
        </el-form-item>
        <el-form-item label="排序号" prop="sortNo">
          <el-input-number v-model="catForm.sortNo" :min="0" :max="999" :step="1" />
        </el-form-item>
        <el-form-item label="是否启用" prop="enabled">
          <el-switch v-model="catForm.enabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="catDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="catDialog.submitting" @click="submitCategory">保存</el-button>
      </template>
    </el-dialog>

    <!-- 调整容量 -->
    <el-dialog v-model="capDialog.visible" title="调整处理容量" width="420px" destroy-on-close>
      <template v-if="capDialog.row">
        <p class="dialog-tip">
          工程师：<strong>{{ capDialog.row.name }}</strong>，当前负载
          <strong>{{ capDialog.row.currentLoad }}</strong>，容量不能低于当前负载。
        </p>
        <el-input-number v-model="capDialog.capacity" :min="1" :max="50" :step="1" />
      </template>
      <template #footer>
        <el-button @click="capDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="capDialog.submitting" @click="submitCapacity">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.toolbar {
  margin-bottom: 14px;
}

.spacer {
  flex: 1;
}

.load-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.load-bar {
  flex: 1;
  min-width: 60px;
}

.dialog-tip {
  margin: 0 0 14px;
  font-size: 13px;
  color: #475569;
  line-height: 1.7;
}
</style>