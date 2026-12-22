<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowDown,
  Bell,
  DataAnalysis,
  EditPen,
  Expand,
  Fold,
  List,
  Setting,
  SwitchButton,
  Tickets,
  User,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { ROLE_HOME, ROLE_LABEL } from '@/constants/dict'
import { getNotifications, getUnreadCount, markAllRead, markRead } from '@/api/notifications'
import { changePassword } from '@/api/users'
import { formatDateTime } from '@/utils/format'

const NOTICE_LABEL = {
  NEW_TICKET: '新工单',
  TASK_ASSIGNED: '新任务',
  RESULT_READY: '待验收',
  ACCEPTED: '已验收',
  REWORK: '需返工',
  RECALL: '已回收',
  CLOSED: '已关闭',
  PENDING_USER: '待审核',
  AUDIT_RESULT: '审核结果',
  OVERDUE: '超时预警',
}

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const collapsed = ref(false)

// 侧边栏菜单按角色固定配置（B 合并后「提交工单」仅 REPORTER 可用，调度员不再代报）
const MENUS = {
  REPORTER: [
    { path: '/reporter/submit', title: '提交工单', icon: EditPen },
    { path: '/reporter/tickets', title: '我的工单', icon: Tickets },
    { path: '/reporter/all-tickets', title: '全部工单', icon: List },
  ],
  DISPATCHER: [
    { path: '/dispatcher/tickets', title: '工单调度', icon: Tickets },
    { path: '/dispatcher/stats', title: '统计看板', icon: DataAnalysis },
    { path: '/dispatcher/master', title: '主数据', icon: Setting },
    { path: '/dispatcher/audit', title: '账号审核', icon: User },
    { path: '/dispatcher/users', title: '账号管理', icon: Setting },
  ],
  ENGINEER: [
    { path: '/engineer/tickets', title: '我的任务', icon: List },
    { path: '/engineer/all-tickets', title: '全部工单', icon: Tickets },
    { path: '/engineer/profile', title: '我的能力档案', icon: DataAnalysis },
  ],
}

const role = computed(() => auth.role)
const menuList = computed(() => MENUS[role.value] || [])
const roleLabel = computed(() => ROLE_LABEL[role.value] || role.value || '')
const homePath = computed(() => ROLE_HOME[role.value] || '/login')

const activeMenu = computed(() => {
  if (route.path.startsWith('/tickets/')) {
    // 从「全部工单」进入详情时，侧栏保持高亮在「全部工单」
    if (route.query.from === 'all') {
      if (role.value === 'REPORTER') return '/reporter/all-tickets'
      if (role.value === 'ENGINEER') return '/engineer/all-tickets'
      return '/dispatcher/tickets'
    }
    if (role.value === 'REPORTER') return '/reporter/tickets'
    if (role.value === 'ENGINEER') return '/engineer/tickets'
    return '/dispatcher/tickets'
  }
  return route.path
})

const currentTitle = computed(() => route.meta?.title || '工作台')

const avatarText = computed(() => {
  const name = auth.user?.realName || auth.user?.username || ''
  return name ? name.slice(0, 1) : '我'
})

/* 顶栏时钟（与参考布局一致的「实时时间」） */
const nowText = ref('')
let clockTimer = null
function pad(n) {
  return String(n).padStart(2, '0')
}
function refreshClock() {
  const d = new Date()
  const week = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()]
  nowText.value = `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${week} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}
/* 站内通知：未读角标定时轮询，抽屉里可标记已读并跳转工单 */
const unreadCount = ref(0)
const notifications = ref([])
const drawerVisible = ref(false)
let notifyTimer = null

async function fetchUnread() {
  try {
    unreadCount.value = Number(await getUnreadCount() || 0)
  } catch (e) {
    /* 拦截器已提示，静默即可 */
  }
}

async function openNotifications() {
  drawerVisible.value = true
  try {
    notifications.value = await getNotifications()
  } catch (e) {
    notifications.value = []
  }
}

async function readAll() {
  try {
    await markAllRead()
    unreadCount.value = 0
    notifications.value = notifications.value.map((n) => ({ ...n, isRead: 1 }))
    ElMessage.success('已全部标记为已读')
  } catch (e) {
    /* 拦截器已提示 */
  }
}

async function openNotification(n) {
  if (!n.isRead) {
    try {
      await markRead(n.id)
      n.isRead = 1
      unreadCount.value = Math.max(0, unreadCount.value - 1)
    } catch (e) {
      /* 拦截器已提示 */
    }
  }
  if (n.ticketId) {
    drawerVisible.value = false
    router.push(`/tickets/${n.ticketId}`)
  }
}

onMounted(() => {
  refreshClock()
  clockTimer = setInterval(refreshClock, 1000)
  fetchUnread()
  notifyTimer = setInterval(fetchUnread, 30000)
})
onBeforeUnmount(() => {
  if (clockTimer) clearInterval(clockTimer)
  if (notifyTimer) clearInterval(notifyTimer)
})

function goHome() {
  router.push(homePath.value)
}

const pwdDialog = reactive({ visible: false, submitting: false, oldPassword: '', newPassword: '', confirmPassword: '' })

function openPassword() {
  pwdDialog.oldPassword = ''
  pwdDialog.newPassword = ''
  pwdDialog.confirmPassword = ''
  pwdDialog.visible = true
}

async function submitPassword() {
  if (pwdDialog.newPassword !== pwdDialog.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(pwdDialog.newPassword)) {
    ElMessage.warning('新密码需 8-32 位且包含字母和数字')
    return
  }
  pwdDialog.submitting = true
  try {
    await changePassword({ oldPassword: pwdDialog.oldPassword, newPassword: pwdDialog.newPassword })
    ElMessage.success('密码修改成功，请妥善保管')
    pwdDialog.visible = false
  } finally {
    pwdDialog.submitting = false
  }
}

async function handleCommand(cmd) {
  if (cmd === 'password') {
    openPassword()
    return
  }
  if (cmd !== 'logout') return
  try {
    await ElMessageBox.confirm('确定要退出当前账号吗？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
    })
  } catch (e) {
    return
  }
  await auth.logout()
  try {
    sessionStorage.removeItem('g01_login_redirect')
  } catch (e) {
    /* sessionStorage 不可用时忽略 */
  }
  ElMessage.success('已退出登录')
  router.replace('/login')
}
</script>

<template>
  <div class="layout" :class="{ collapsed }">
    <!-- 侧边栏 -->
    <aside class="aside">
      <div class="logo" @click="goHome">
        <div class="logo-mark">
          <el-icon><Tickets /></el-icon>
        </div>
        <div v-show="!collapsed" class="logo-text">
          <span class="logo-cn">智能工单分派</span>
          <span class="logo-en">TICKET DISPATCH</span>
        </div>
      </div>

      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        class="side-menu"
      >
        <el-menu-item v-for="m in menuList" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <template #title>{{ m.title }}</template>
        </el-menu-item>
      </el-menu>

      <div class="aside-foot">
        <span class="pulse-dot" />
        <span v-show="!collapsed">T09 · 工单全流程留痕</span>
      </div>
    </aside>

    <!-- 主区域 -->
    <div class="main">
      <header class="header">
        <div class="header-left">
          <span class="collapse-btn" :title="collapsed ? '展开菜单' : '收起菜单'" @click="collapsed = !collapsed">
            <el-icon><Expand v-if="collapsed" /><Fold v-else /></el-icon>
          </span>
          <div class="crumb">
            <span class="link" @click="goHome">首页</span>
            <span class="sep">/</span>
            <span class="current">{{ currentTitle }}</span>
          </div>
        </div>

        <div class="header-right">
          <el-badge :value="unreadCount" :hidden="unreadCount === 0" :max="99" class="bell-badge">
            <el-button circle :icon="Bell" title="消息通知" @click="openNotifications" />
          </el-badge>
          <span class="clock">{{ nowText }}</span>
          <el-tag size="small" effect="dark" round class="role-tag">{{ roleLabel }}</el-tag>

          <el-dropdown trigger="click" @command="handleCommand">
            <span class="user-info">
              <span class="avatar">{{ avatarText }}</span>
              <span class="user-name">{{ auth.user?.realName || auth.user?.username }}</span>
              <el-icon class="arrow"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  <div class="dd-user">
                    <div class="dd-name">{{ auth.user?.realName }}（{{ auth.user?.username }}）</div>
                    <div class="dd-sub">{{ auth.user?.dept || '—' }} · {{ auth.user?.roleLabel || roleLabel }}</div>
                  </div>
                </el-dropdown-item>
                <el-dropdown-item divided command="password" :icon="EditPen">修改密码</el-dropdown-item>
                <el-dropdown-item command="logout" :icon="SwitchButton">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="main-body">
        <router-view />
      </main>
    </div>

    <!-- 站内通知抽屉 -->
    <el-drawer v-model="drawerVisible" title="消息通知" size="380px" destroy-on-close>
      <template #header>
        <div class="drawer-head">
          <strong>消息通知</strong>
          <el-button link type="primary" @click="readAll">全部已读</el-button>
        </div>
      </template>
      <div v-if="!notifications.length" class="muted small" style="text-align: center; padding: 30px 0">
        暂无消息
      </div>
      <div v-else class="notice-list">
        <div v-for="n in notifications" :key="n.id" class="notice-item"
             :class="{ unread: !n.isRead }" @click="openNotification(n)">
          <div class="notice-top">
            <el-tag size="small" :type="n.type === 'OVERDUE' || n.type === 'REWORK' ? 'danger' : 'primary'" effect="light">
              {{ NOTICE_LABEL[n.type] || n.type }}
            </el-tag>
            <span class="notice-time">{{ formatDateTime(n.createTime) }}</span>
          </div>
          <div class="notice-title">{{ n.title }}<span v-if="!n.isRead" class="unread-dot" /></div>
          <div class="notice-content">{{ n.content || '—' }}</div>
        </div>
      </div>
    </el-drawer>

    <!-- 本人修改密码 -->
    <el-dialog v-model="pwdDialog.visible" title="修改密码" width="420px" destroy-on-close>
      <el-form label-position="top" @keyup.enter="submitPassword">
        <el-form-item label="原密码">
          <el-input v-model="pwdDialog.oldPassword" type="password" show-password clearable />
        </el-form-item>
        <el-form-item label="新密码（8-32 位，含字母和数字）">
          <el-input v-model="pwdDialog.newPassword" type="password" show-password clearable />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="pwdDialog.confirmPassword" type="password" show-password clearable />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="pwdDialog.submitting" @click="submitPassword">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.layout {
  height: 100vh;
  display: flex;
  background: var(--bg-root);
  color: var(--t-main);
  overflow: hidden;
}

/* ---------- 侧边栏 ---------- */
.aside {
  width: 226px;
  flex-shrink: 0;
  background: #fff;
  border-right: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
  overflow: hidden;
}

.layout.collapsed .aside {
  width: 66px;
}

.logo {
  height: 64px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  cursor: pointer;
  user-select: none;
}

.layout.collapsed .logo {
  padding: 0 15px;
}

.logo-mark {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: #fff;
  font-size: 20px;
  background: linear-gradient(135deg, #1fc9c0, var(--c-primary));
  box-shadow: 0 6px 14px rgba(0, 168, 160, 0.26);
}

.logo-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
  white-space: nowrap;
}

.logo-cn {
  font-size: 15px;
  font-weight: 700;
  color: var(--t-main);
  letter-spacing: 0.5px;
}

.logo-en {
  margin-top: 2px;
  font-size: 10px;
  color: var(--t-dim);
  letter-spacing: 1px;
}

.side-menu {
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
  border-right: none;
  padding: 6px 0;
  --el-menu-bg-color: transparent;
  --el-menu-text-color: var(--t-sub);
  --el-menu-active-color: var(--c-primary);
  --el-menu-hover-bg-color: var(--bg-hover);
  --el-menu-item-height: 44px;
  --el-menu-item-font-size: 14px;
  --el-menu-border-color: transparent;
  --el-menu-base-level-padding: 16px;
  --el-menu-icon-width: 24px;
}

.side-menu :deep(.el-menu-item) {
  height: 44px;
  line-height: 44px;
  margin: 3px 10px;
  border-radius: 8px;
  letter-spacing: 0.3px;
}

.layout.collapsed .side-menu :deep(.el-menu-item) {
  margin: 3px 6px;
}

.side-menu :deep(.el-menu-item.is-active) {
  background: color-mix(in srgb, var(--c-primary) 10%, #ffffff);
  font-weight: 600;
}

.side-menu :deep(.el-menu-item .el-icon) {
  color: inherit;
}

.aside-foot {
  height: 42px;
  flex-shrink: 0;
  border-top: 1px solid var(--line);
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 18px;
  font-size: 12px;
  color: var(--t-dim);
  white-space: nowrap;
  letter-spacing: 0.3px;
}

.layout.collapsed .aside-foot {
  justify-content: center;
  padding: 0;
}

.pulse-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--c-success);
  flex-shrink: 0;
}

/* ---------- 主区域 ---------- */
.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.header {
  height: 64px;
  flex-shrink: 0;
  background: #fff;
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 22px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.collapse-btn {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  color: var(--t-sub);
  cursor: pointer;
  font-size: 18px;
  transition: background 0.15s, color 0.15s;
  flex-shrink: 0;
}

.collapse-btn:hover {
  background: var(--bg-hover);
  color: var(--c-primary);
}

.crumb {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  color: var(--t-dim);
  white-space: nowrap;
}

.crumb .sep {
  color: #c9d1d9;
}

.crumb .link {
  cursor: pointer;
}

.crumb .link:hover {
  color: var(--c-primary);
}

.crumb .current {
  color: var(--t-main);
  font-weight: 600;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.clock {
  font-size: 13px;
  color: var(--t-sub);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.role-tag {
  border-color: var(--c-primary);
  background: var(--c-primary);
  letter-spacing: 0.5px;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 8px 4px 4px;
  border-radius: 999px;
  cursor: pointer;
  outline: none;
  transition: background 0.15s;
}

.user-info:hover {
  background: var(--bg-hover);
}

.avatar {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  background: linear-gradient(135deg, #1fc9c0, var(--c-primary));
}

.user-name {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--t-main);
  white-space: nowrap;
}

.arrow {
  font-size: 12px;
  color: var(--t-dim);
}

.main-body {
  flex: 1;
  overflow-y: auto;
  padding: 20px 22px 42px;
}

.dd-user {
  line-height: 1.5;
  padding: 2px 0;
}

.dd-name {
  font-size: 13px;
  color: var(--t-main);
  font-weight: 600;
}

.dd-sub {
  font-size: 12px;
  color: var(--t-dim);
}

.bell-badge {
  margin-right: 4px;
}

.drawer-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  font-size: 16px;
}

.notice-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.notice-item {
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 10px 12px;
  cursor: pointer;
  transition: border-color 0.15s;
}

.notice-item:hover {
  border-color: var(--c-primary);
}

.notice-item.unread {
  background: color-mix(in srgb, var(--c-primary) 5%, #ffffff);
}

.notice-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.notice-time {
  font-size: 12px;
  color: var(--t-dim);
}

.notice-title {
  margin-top: 7px;
  font-size: 14px;
  font-weight: 600;
  color: var(--t-main);
}

.unread-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #f56c6c;
  margin-left: 6px;
  vertical-align: middle;
}

.notice-content {
  margin-top: 4px;
  font-size: 12px;
  color: var(--t-sub);
  line-height: 1.6;
}

@media (max-width: 900px) {
  .clock {
    display: none;
  }
}
</style>
