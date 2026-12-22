<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Lock, Tickets, User } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { ROLE_HOME } from '@/constants/dict'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const loading = ref(false)
const pendingTip = ref(false)
const form = reactive({
  username: typeof route.query.username === 'string' ? route.query.username : '',
  password: '',
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const demoAccounts = [
  { label: '调度员', username: 'dispatcher01', desc: '确认/驳回建议、派单、看板' },
  { label: '工程师', username: 'engineer01', desc: '接单、提交处理结果' },
  { label: '提交人', username: 'reporter01', desc: '提交工单、预览建议、验收' },
]

function fillDemo(acc) {
  form.username = acc.username
  form.password = 'Test@1234'
}

// 登录后回跳：只有目标页存在且当前角色有权限时才回原地址，否则回角色首页（避免登录后直接落到 403）
function resolveAfterLogin(redirect) {
  const home = ROLE_HOME[auth.role] || '/'
  const path = typeof redirect === 'string' ? redirect.split('?')[0] : ''
  if (!path || !path.startsWith('/') || path.startsWith('//') || ['/login', '/register', '/401', '/403'].includes(path)) {
    return home
  }
  try {
    const target = router.resolve(redirect)
    const roles = target.meta?.roles
    if (!roles || roles.includes(auth.role)) return target.fullPath || redirect
  } catch (e) {
    /* 地址无法解析时回落到角色首页 */
  }
  return home
}

async function handleLogin() {
  if (loading.value || !formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  loading.value = true
  try {
    await auth.login({ username: form.username.trim(), password: form.password })
    ElMessage.success(`欢迎回来，${auth.user?.realName || auth.user?.username}`)
    let redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    if (!redirect) {
      try {
        redirect = sessionStorage.getItem('g01_login_redirect') || ''
        sessionStorage.removeItem('g01_login_redirect')
      } catch (e) {
        redirect = ''
      }
    }
    router.replace(resolveAfterLogin(redirect))
  } catch (e) {
    pendingTip.value = String(e?.message || '').includes('待审核')
    /* 其他错误信息已由请求拦截器提示 */
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <!-- 顶部品牌栏 -->
    <header class="topbar">
      <div class="topbar-brand">
        <div class="brand-mark">
          <el-icon><Tickets /></el-icon>
        </div>
        <div class="brand-text">
          <div class="brand-cn">智能工单分派助手</div>
          <div class="brand-en">SMART TICKET DISPATCH</div>
        </div>
      </div>
      <div class="topbar-right">
        <span>提交人 / 调度员 / 工程师</span>
        <span class="sep">|</span>
        <span>JavaWeb 期末项目</span>
        <span class="sep">|</span>
        <span>v1.0</span>
      </div>
    </header>

    <main class="login-main">
      <!-- 左侧品牌区 -->
      <section class="brand-side">
        <div class="eyebrow">EXPLAINABLE DISPATCH ENGINE</div>
        <h1>智能工单分派助手</h1>
        <div class="sub-en">Smart Ticket Dispatch Assistant</div>
        <p class="brand-desc">
          在「提交」与「派单」之间加入可解释的分派建议引擎：建议只是建议，必须由调度员确认后才真正派单。
        </p>

        <ul class="points">
          <li>
            <span class="num">01</span>
            <div><strong>关键词匹配</strong>给出分类建议、命中词与可解释理由</div>
          </li>
          <li>
            <span class="num">02</span>
            <div><strong>多维权重评分</strong>给出候选工程师、置信度与低置信提醒</div>
          </li>
          <li>
            <span class="num">03</span>
            <div><strong>五状态流转</strong>全程留痕，建议采纳率与平均处理时长可统计</div>
          </li>
        </ul>

        <div class="brand-foot">G01 · T09 · 前后端分离 · Spring Boot 3 + Vue 3</div>
      </section>

      <!-- 右侧登录框 -->
      <section class="login-side">
        <div class="login-box">
          <div class="box-head">
            <div class="box-icon">
              <el-icon><Lock /></el-icon>
            </div>
            <div>
              <h3>登录工作台</h3>
              <span class="box-sub">ACCOUNT LOGIN</span>
            </div>
          </div>

          <el-alert v-if="pendingTip" type="warning" :closable="false" show-icon
                    title="账号待审核"
                    description="工程师注册账号需由调度员在「账号审核」中通过后才可登录，请稍后再试。"
                    style="margin-bottom: 16px" />

          <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="handleLogin">
            <el-form-item prop="username">
              <el-input v-model="form.username" placeholder="用户名" :prefix-icon="User" clearable />
            </el-form-item>
            <el-form-item prop="password">
              <el-input
                v-model="form.password"
                type="password"
                placeholder="密码"
                :prefix-icon="Lock"
                show-password
              />
            </el-form-item>
            <el-button type="primary" class="login-btn" :loading="loading" @click="handleLogin">
              进 入 工 作 台
            </el-button>
          </el-form>

          <div class="switch-line">
            还没有账号？<router-link to="/register">注册提交人账号</router-link>
          </div>

          <div class="demo-box">
            <div class="demo-title">演示账号（点击填充，密码统一 <code>Test@1234</code>）</div>
            <div class="demo-list">
              <button
                v-for="acc in demoAccounts"
                :key="acc.username"
                type="button"
                class="demo-item"
                @click="fillDemo(acc)"
              >
                <span class="demo-role">{{ acc.label }}</span>
                <span class="demo-user mono">{{ acc.username }}</span>
                <span class="demo-desc">{{ acc.desc }}</span>
              </button>
            </div>
          </div>
        </div>
      </section>
    </main>

    <footer class="login-foot">G01 · T09 智能工单分派助手 · Vue 3 + Element Plus + Spring Boot 3</footer>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(900px 520px at 88% -10%, rgba(0, 168, 160, 0.14), transparent 62%),
    radial-gradient(700px 460px at 4% 108%, rgba(107, 127, 215, 0.1), transparent 62%),
    linear-gradient(180deg, #eef4f6 0%, #f3f7f8 48%, #e9f1f3 100%);
}

/* ---------- 顶栏 ---------- */
.topbar {
  height: 64px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 32px;
}

.topbar-brand {
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  color: #fff;
  font-size: 19px;
  background: linear-gradient(135deg, #1fc9c0, var(--c-primary));
  box-shadow: 0 6px 14px rgba(0, 168, 160, 0.26);
}

.brand-text {
  line-height: 1.2;
}

.brand-cn {
  font-size: 15px;
  font-weight: 700;
  color: var(--t-main);
  letter-spacing: 0.5px;
}

.brand-en {
  font-size: 10px;
  color: var(--t-dim);
  letter-spacing: 1px;
  margin-top: 2px;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12.5px;
  color: var(--t-sub);
  white-space: nowrap;
}

.topbar-right .sep {
  color: #c5d0d7;
}

/* ---------- 主体 ---------- */
.login-main {
  flex: 1;
  display: grid;
  grid-template-columns: 1fr 460px;
  align-items: center;
  gap: 40px;
  width: 100%;
  max-width: 1180px;
  margin: 0 auto;
  padding: 12px 32px 24px;
}

.brand-side {
  padding-right: 12px;
}

.eyebrow {
  display: inline-block;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 2.4px;
  color: var(--c-primary-2);
  margin-bottom: 16px;
}

.brand-side h1 {
  margin: 0;
  font-size: 40px;
  line-height: 1.25;
  font-weight: 800;
  letter-spacing: 2px;
  color: var(--t-main);
}

.sub-en {
  margin-top: 10px;
  font-size: 16px;
  letter-spacing: 0.8px;
  color: var(--c-primary-2);
  font-weight: 500;
}

.brand-desc {
  margin: 22px 0 26px;
  max-width: 480px;
  font-size: 14.5px;
  line-height: 1.9;
  color: var(--t-sub);
}

.points {
  list-style: none;
  margin: 0;
  padding: 0;
  max-width: 500px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.points li {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 16px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  font-size: 13.5px;
  color: var(--t-sub);
  line-height: 1.6;
}

.points li strong {
  color: var(--t-main);
  font-weight: 600;
  margin-right: 6px;
}

.points .num {
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 1px;
  color: var(--c-primary);
  flex-shrink: 0;
}

.brand-foot {
  margin-top: 30px;
  font-size: 12px;
  color: var(--t-dim);
  letter-spacing: 0.5px;
}

/* ---------- 登录框 ---------- */
.login-side {
  display: flex;
  justify-content: center;
}

.login-box {
  width: 100%;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 30px 32px 26px;
  box-shadow: 0 18px 40px rgba(15, 40, 45, 0.08);
}

.box-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 24px;
}

.box-icon {
  width: 42px;
  height: 42px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: var(--c-primary);
  font-size: 20px;
  background: color-mix(in srgb, var(--c-primary) 10%, #ffffff);
  border: 1px solid color-mix(in srgb, var(--c-primary) 20%, #ffffff);
}

.box-head h3 {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
  color: var(--t-main);
  letter-spacing: 0.5px;
}

.box-sub {
  display: block;
  margin-top: 3px;
  font-size: 11px;
  letter-spacing: 1.6px;
  color: var(--t-dim);
}

.login-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  letter-spacing: 2px;
  border-radius: 8px;
  margin-top: 2px;
}

.switch-line {
  margin: 16px 0 20px;
  font-size: 13px;
  color: var(--t-sub);
  text-align: center;
}

.demo-box {
  padding: 14px 14px 12px;
  border-radius: 10px;
  background: #f7fafb;
  border: 1px dashed var(--line-strong);
}

.demo-title {
  font-size: 12px;
  color: var(--t-sub);
  margin-bottom: 10px;
}

.demo-title code {
  padding: 1px 6px;
  border-radius: 4px;
  background: #eef3f5;
  color: #2f3b45;
  font-size: 12px;
}

.demo-list {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.demo-item {
  display: grid;
  grid-template-columns: 52px 106px 1fr;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid var(--line);
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: all 0.15s;
  font-family: inherit;
}

.demo-item:hover {
  border-color: color-mix(in srgb, var(--c-primary) 45%, #ffffff);
  background: color-mix(in srgb, var(--c-primary) 6%, #ffffff);
}

.demo-role {
  font-size: 12px;
  font-weight: 700;
  color: var(--c-primary-2);
}

.demo-user {
  font-size: 12.5px;
  color: var(--t-main);
}

.demo-desc {
  font-size: 12px;
  color: var(--t-dim);
  text-align: right;
}

.login-foot {
  padding: 0 32px 18px;
  text-align: center;
  font-size: 12px;
  color: var(--t-dim);
  letter-spacing: 0.4px;
}

@media (max-width: 900px) {
  .login-main {
    grid-template-columns: 1fr;
    padding: 12px 18px 20px;
  }
  .brand-side {
    display: none;
  }
  .topbar-right {
    display: none;
  }
  .topbar {
    padding: 0 18px;
  }
}
</style>
