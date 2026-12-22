<script setup>
import { computed, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Lock } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { ROLE_HOME, ROLE_LABEL } from '@/constants/dict'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const loginRequired = computed(() => route.path === '/401')
const homePath = computed(() => ROLE_HOME[auth.role] || '/login')
const fromPath = computed(() => String(route.query.from || '').trim())
const allowedRoleLabels = computed(() => {
  const roles = String(route.query.required || '').split(',').map((role) => role.trim()).filter(Boolean)
  return roles.map((role) => ROLE_LABEL[role] || role).join(' / ')
})
const accountLabel = computed(() =>
  auth.user?.name || auth.user?.realName || auth.user?.nickname || auth.user?.username || '当前账号'
)
const currentRoleLabel = computed(() => ROLE_LABEL[auth.role] || auth.role || '未登录')

const probe = reactive({ loading: false, status: null, message: '', raw: '' })
const canProbe = computed(() => Boolean(auth.token) && auth.role !== 'DISPATCHER')

function goLogin() {
  if (fromPath.value) {
    // 地址栏保持干净的 /login；只在本标签页暂存回跳目标，登录成功后仍自动回原页面
    try {
      sessionStorage.setItem('g01_login_redirect', fromPath.value)
    } catch (e) {
      /* 隐私模式等禁用 sessionStorage 时仍允许返回登录页 */
    }
  }
  router.replace('/login')
}

async function probeUsersApi() {
  if (probe.loading) return
  probe.loading = true
  probe.status = null
  probe.message = ''
  probe.raw = ''
  try {
    const response = await fetch('/api/users', {
      headers: {
        Authorization: `Bearer ${auth.token}`,
        Accept: 'application/json',
      },
    })
    const text = await response.text()
    let body = null
    try {
      body = JSON.parse(text)
    } catch (e) {
      /* 非 JSON 响应时保留原文作为证据 */
    }
    probe.status = response.status
    probe.message = body?.message || `HTTP ${response.status}`
    probe.raw = text
  } catch (e) {
    probe.message = `请求失败：${e?.message || '网络异常'}`
  } finally {
    probe.loading = false
  }
}
</script>

<template>
  <div class="forbidden-page" :class="{ 'login-required': loginRequired }">
    <div class="forbidden-shell">
      <section class="forbidden-box">
        <div class="denied-icon"><el-icon><Lock /></el-icon></div>
        <div class="denied-kicker">
          {{ loginRequired ? 'LOGIN REQUIRED · 401 UNAUTHENTICATED' : 'ACCESS DENIED · ROUTE GUARD BLOCKED' }}
        </div>
        <div class="code">{{ loginRequired ? '401' : '403' }}</div>
        <h1>{{ loginRequired ? '请先登录后再访问' : '当前角色无权访问该页面' }}</h1>
        <p v-if="loginRequired" class="lead">
          路由守卫已在页面层拦截：当前窗口尚未登录，受保护的页面和数据不会加载。
          这不是权限不足（403），而是未认证（401）。请先登录，登录成功后会自动回到刚才想访问的页面。
        </p>
        <p v-else class="lead">
          路由守卫已在页面层拦截：你的角色没有这个页面的访问权限，页面菜单和按钮本身也不会展示。
        </p>

        <div v-if="loginRequired" class="context-grid">
          <div class="context-item">
            <span>当前状态</span>
            <strong>未登录</strong>
          </div>
          <div class="context-item">
            <span>尝试访问</span>
            <code>{{ fromPath || '未记录路径' }}</code>
          </div>
          <div class="context-item">
            <span>登录后可访问</span>
            <strong>{{ allowedRoleLabels || '已登录用户' }}</strong>
          </div>
        </div>
        <div v-else class="context-grid">
          <div class="context-item">
            <span>当前身份</span>
            <strong>{{ currentRoleLabel }} · {{ accountLabel }}</strong>
          </div>
          <div class="context-item">
            <span>尝试访问</span>
            <code>{{ fromPath || '未记录路径' }}</code>
          </div>
          <div class="context-item">
            <span>允许角色</span>
            <strong>{{ allowedRoleLabels || '仅特定角色' }}</strong>
          </div>
        </div>

        <div v-if="loginRequired" class="actions">
          <el-button type="primary" @click="goLogin">去登录</el-button>
          <span class="login-return-tip">登录成功后将回到 {{ fromPath || '工作台' }}</span>
        </div>
        <div v-else class="actions">
          <el-button type="primary" @click="router.replace(homePath)">返回我的工作台</el-button>
          <el-button @click="router.replace('/login')">切换账号</el-button>
        </div>
      </section>

      <section v-if="fromPath && auth.token" class="probe-card">
        <div class="probe-head">
          <span class="probe-badge">第 3 层 · 接口级验证</span>
          <div>
            <h2>不经过页面，直接请求后端试试</h2>
            <p>
              点击按钮用当前登录 token 直接请求 <code>GET /api/users</code>。打开 F12 → Network 后，
              这里会出现一条红色的 <b>403</b>；后端 <code>@RequireRole</code> 不会信任前端隐藏。
            </p>
          </div>
        </div>

        <div v-if="canProbe" class="probe-actions">
          <el-button type="danger" plain :loading="probe.loading" @click="probeUsersApi">
            用当前身份发送越权请求
          </el-button>
          <span class="probe-tip"><code>Authorization: Bearer &lt;当前 token&gt;</code></span>
        </div>
        <p v-else class="probe-tip">当前角色是调度员，本来就有 <code>/api/users</code> 的权限；请用工程师或提交人账号来验证接口级拦截。</p>

        <div v-if="probe.status" class="probe-result" :class="{ 'is-denied': probe.status === 403 }">
          <div class="probe-result-head">
            <span class="result-code">HTTP {{ probe.status }}</span>
            <strong>{{ probe.message }}</strong>
          </div>
          <code class="probe-raw">{{ probe.raw }}</code>
        </div>
        <p v-else-if="probe.message" class="probe-error">{{ probe.message }}</p>
      </section>
    </div>
  </div>
</template>

<style scoped>
.forbidden-page {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 28px;
  overflow: hidden;
  background:
    radial-gradient(820px 480px at 90% -12%, rgba(0, 168, 160, 0.16), transparent 62%),
    radial-gradient(560px 420px at 0% 110%, rgba(229, 100, 95, 0.09), transparent 64%),
    linear-gradient(180deg, #eef5f6 0%, #f4f8f9 52%, #e9f1f3 100%);
}

.forbidden-page::before {
  content: '';
  position: absolute;
  right: -140px;
  top: 12%;
  width: 420px;
  height: 420px;
  border: 48px solid rgba(0, 168, 160, 0.055);
  border-radius: 50%;
  pointer-events: none;
}

.forbidden-shell {
  position: relative;
  z-index: 1;
  width: min(760px, 100%);
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.forbidden-box {
  width: 100%;
  padding: 32px 36px 30px;
  text-align: center;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid #e1ebee;
  border-radius: 22px;
  box-shadow: 0 22px 52px rgba(15, 40, 45, 0.1);
}

.denied-icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  margin: 0 auto 9px;
  border-radius: 14px;
  color: #c14d49;
  background: rgba(229, 100, 95, 0.1);
}

.denied-icon .el-icon {
  font-size: 23px;
}

.denied-kicker {
  font-size: 10.5px;
  line-height: 1.4;
  font-weight: 700;
  letter-spacing: 1.7px;
  color: #b1544d;
}

.forbidden-page.login-required .denied-icon {
  color: #0c8a82;
  background: rgba(0, 168, 160, 0.1);
}

.forbidden-page.login-required .denied-kicker {
  color: #0d827b;
}

.login-return-tip {
  align-self: center;
  color: var(--t-dim);
  font-size: 12px;
}

.code {
  margin-top: -3px;
  font-size: 78px;
  font-weight: 900;
  line-height: 1.08;
  letter-spacing: 4px;
  background: linear-gradient(135deg, #1cc8bf, var(--c-primary-2));
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

h1 {
  margin: 3px 0 8px;
  font-size: 22px;
  color: var(--t-main);
  letter-spacing: 0.5px;
}

.lead {
  max-width: 560px;
  margin: 0 auto;
  color: var(--t-sub);
  font-size: 13.5px;
  line-height: 1.75;
}

.context-grid {
  display: grid;
  grid-template-columns: 1.1fr 1.25fr 0.75fr;
  gap: 10px;
  margin-top: 20px;
  text-align: left;
}

.context-item {
  min-width: 0;
  padding: 11px 12px;
  border: 1px solid #e9f0f2;
  border-radius: 10px;
  background: #f8fbfc;
}

.context-item > span {
  display: block;
  margin-bottom: 4px;
  color: var(--t-dim);
  font-size: 11.5px;
}

.context-item strong,
.context-item code {
  display: block;
  overflow: hidden;
  color: var(--t-main);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.context-item code {
  color: #b1544d;
  font-family: Consolas, Monaco, ui-monospace, monospace;
  font-weight: 500;
}

.actions {
  margin-top: 22px;
  display: flex;
  justify-content: center;
  gap: 12px;
  flex-wrap: wrap;
}

.probe-card {
  padding: 18px 22px 20px;
  border: 1px solid #f0d7d4;
  border-left: 4px solid #e5645f;
  border-radius: 16px;
  background: rgba(255, 252, 252, 0.95);
  box-shadow: 0 10px 30px rgba(60, 37, 33, 0.045);
}

.probe-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.probe-badge {
  flex-shrink: 0;
  margin-top: 2px;
  padding: 4px 8px;
  border-radius: 6px;
  color: #a33e39;
  background: #fbe7e5;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}

.probe-head h2 {
  margin: 0;
  color: var(--t-main);
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 0.2px;
}

.probe-head p {
  margin: 6px 0 0;
  color: var(--t-sub);
  font-size: 12.5px;
  line-height: 1.75;
}

code {
  padding: 1px 5px;
  border-radius: 4px;
  color: #7d4a43;
  background: #fbf0ef;
  font-family: Consolas, Monaco, ui-monospace, monospace;
  font-size: 0.95em;
}

.probe-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 14px;
}

.probe-tip {
  color: var(--t-dim);
  font-size: 12px;
}

.probe-result {
  margin-top: 15px;
  padding: 11px 13px;
  border: 1px solid #dce9ed;
  border-radius: 10px;
  background: #f6fbfc;
  text-align: left;
}

.probe-result.is-denied {
  border-color: #f0c8c5;
  background: #fff6f5;
}

.probe-result-head {
  display: flex;
  align-items: center;
  gap: 9px;
  flex-wrap: wrap;
}

.result-code {
  padding: 2px 7px;
  border-radius: 5px;
  color: #fff;
  background: #e5645f;
  font-size: 11.5px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.probe-result-head strong {
  color: #913e3a;
  font-size: 13px;
}

.probe-raw {
  display: block;
  margin-top: 8px;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  background: rgba(255, 255, 255, 0.7);
  color: #7a514b;
  font-weight: 400;
}

.probe-error {
  margin: 12px 0 0;
  color: #b1544d;
  font-size: 12.5px;
}

@media (max-width: 700px) {
  .forbidden-page {
    padding: 16px;
  }

  .forbidden-box {
    padding: 26px 20px 24px;
  }

  .context-grid {
    grid-template-columns: 1fr;
  }

  .probe-head {
    flex-direction: column;
    gap: 8px;
  }
}
</style>
