<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ROLE_HOME } from '@/constants/dict'

const router = useRouter()
const auth = useAuthStore()

const homePath = computed(() => ROLE_HOME[auth.role] || '/login')
</script>

<template>
  <div class="forbidden-page">
    <div class="forbidden-box">
      <div class="code">403</div>
      <h1>当前角色无权访问该页面</h1>
      <p class="muted">页面入口已按角色隐藏；如果手动输入了地址，请返回你的工作台。</p>
      <div class="actions">
        <el-button type="primary" @click="router.replace(homePath)">返回我的工作台</el-button>
        <el-button @click="router.replace('/login')">切换账号</el-button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.forbidden-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background:
    radial-gradient(900px 520px at 88% -10%, rgba(0, 168, 160, 0.14), transparent 62%),
    linear-gradient(180deg, #eef4f6 0%, #f3f7f8 48%, #e9f1f3 100%);
}

.forbidden-box {
  width: 100%;
  max-width: 520px;
  padding: 40px 32px 34px;
  text-align: center;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 12px;
  box-shadow: 0 18px 40px rgba(15, 40, 45, 0.08);
}

.code {
  font-size: 84px;
  font-weight: 900;
  line-height: 1;
  letter-spacing: 4px;
  background: linear-gradient(135deg, #1fc9c0, var(--c-primary-2));
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

h1 {
  margin: 14px 0 8px;
  font-size: 20px;
  color: var(--t-main);
  letter-spacing: 0.5px;
}

p {
  margin: 0;
  font-size: 13.5px;
  line-height: 1.7;
}

.actions {
  margin-top: 22px;
  display: flex;
  justify-content: center;
  gap: 12px;
}
</style>