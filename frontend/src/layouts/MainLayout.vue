<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowDown,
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
onMounted(() => {
  refreshClock()
  clockTimer = setInterval(refreshClock, 1000)
})
onBeforeUnmount(() => {
  if (clockTimer) clearInterval(clockTimer)
})

function goHome() {
  router.push(homePath.value)
}

async function handleCommand(cmd) {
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
                <el-dropdown-item divided command="logout" :icon="SwitchButton">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="main-body">
        <router-view />
      </main>
    </div>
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

@media (max-width: 900px) {
  .clock {
    display: none;
  }
}
</style>