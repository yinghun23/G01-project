<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Tickets, User } from '@element-plus/icons-vue'
import { register } from '@/api/auth'

const router = useRouter()
const formRef = ref()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  realName: '',
  phone: '',
  dept: '',
  roleCode: 'REPORTER',
})

function validatePhone(rule, value, callback) {
  if (!value) return callback()
  if (/^1[3-9]\d{9}$/.test(value)) return callback()
  return callback(new Error('手机号格式不正确'))
}

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z][a-zA-Z0-9_]{3,49}$/,
      message: '字母开头，4-50 位，只能包含字母、数字、下划线',
      trigger: 'blur',
    },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 32, message: '密码长度需在 8-32 之间', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).+$/, message: '密码必须同时包含字母和数字', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) =>
        value === form.password ? callback() : callback(new Error('两次输入的密码不一致')),
      trigger: 'blur',
    },
  ],
  realName: [
    { required: true, message: '请输入姓名', trigger: 'blur' },
    { max: 50, message: '姓名不能超过 50 个字符', trigger: 'blur' },
  ],
  phone: [{ validator: validatePhone, trigger: 'blur' }],
  dept: [{ max: 50, message: '部门不能超过 50 个字符', trigger: 'blur' }],
}

async function handleRegister() {
  if (loading.value || !formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  loading.value = true
  try {
    await register({
      username: form.username.trim(),
      password: form.password,
      realName: form.realName.trim(),
      phone: form.phone.trim() || undefined,
      dept: form.dept.trim() || undefined,
      roleCode: form.roleCode,
    })
    if (form.roleCode === 'ENGINEER') {
      ElMessage.success('注册成功：工程师账号已进入待审核，请等待调度员审核通过后登录')
    } else {
      ElMessage.success('注册成功，请登录')
    }
    router.push({ path: '/login', query: { username: form.username.trim() } })
  } catch (e) {
    /* 已由拦截器提示 */
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="register-page">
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
      <router-link class="back-top" to="/login">已有账号？返回登录</router-link>
    </header>

    <main class="register-wrap">
      <div class="register-box">
        <div class="box-head">
          <div class="box-icon">
            <el-icon><User /></el-icon>
          </div>
          <div>
            <h1>注册账号</h1>
            <span class="box-sub">REGISTER · 可选「提交人」或「工程师」（工程师需调度员审核）</span>
          </div>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large" @keyup.enter="handleRegister">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="字母开头，4-50 位，如 reporter05" clearable />
          </el-form-item>

          <el-row :gutter="16">
            <el-col :xs="24" :sm="12">
              <el-form-item label="密码" prop="password">
                <el-input v-model="form.password" type="password" placeholder="8-32 位，含字母和数字" show-password />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="确认密码" prop="confirmPassword">
                <el-input v-model="form.confirmPassword" type="password" placeholder="再次输入密码" show-password />
              </el-form-item>
            </el-col>
          </el-row>

          <el-row :gutter="16">
            <el-col :xs="24" :sm="12">
              <el-form-item label="姓名" prop="realName">
                <el-input v-model="form.realName" placeholder="请输入姓名" clearable />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="手机号（选填）" prop="phone">
                <el-input v-model="form.phone" placeholder="11 位手机号" clearable />
              </el-form-item>
            </el-col>
          </el-row>

          <el-form-item label="部门 / 院系（选填）" prop="dept">
            <el-input v-model="form.dept" placeholder="例如：计算机学院" clearable />
          </el-form-item>

          <el-form-item label="注册角色" prop="roleCode">
            <el-radio-group v-model="form.roleCode">
              <el-radio-button value="REPORTER">提交人</el-radio-button>
              <el-radio-button value="ENGINEER">工程师</el-radio-button>
            </el-radio-group>
          </el-form-item>

          <el-alert v-if="form.roleCode === 'ENGINEER'" type="warning" :closable="false" show-icon
                    title="工程师账号需审核"
                    description="注册后账号状态为「待审核」，将出现在调度员的账号审核列表；审核通过前无法登录。" />

          <el-button type="primary" class="submit-btn" :loading="loading" @click="handleRegister">
            注 册
          </el-button>
        </el-form>

        <div class="back-link">
          已有账号？<router-link to="/login">返回登录</router-link>
        </div>
      </div>
    </main>
  </div>
</template>

<style scoped>
.register-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(900px 520px at 88% -10%, rgba(0, 168, 160, 0.14), transparent 62%),
    radial-gradient(700px 460px at 4% 108%, rgba(107, 127, 215, 0.1), transparent 62%),
    linear-gradient(180deg, #eef4f6 0%, #f3f7f8 48%, #e9f1f3 100%);
}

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

.back-top {
  font-size: 13px;
  color: var(--t-sub);
}

.back-top:hover {
  color: var(--c-primary);
}

.register-wrap {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 12px 18px 40px;
}

.register-box {
  width: 100%;
  max-width: 600px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 28px 32px 24px;
  box-shadow: 0 18px 40px rgba(15, 40, 45, 0.08);
}

.box-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 22px;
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

.box-head h1 {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
  color: var(--t-main);
  letter-spacing: 0.5px;
}

.box-sub {
  display: block;
  margin-top: 3px;
  font-size: 12px;
  letter-spacing: 0.3px;
  color: var(--t-dim);
}

.submit-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  letter-spacing: 2px;
  border-radius: 8px;
  margin-top: 4px;
}

.back-link {
  margin-top: 16px;
  text-align: center;
  font-size: 13px;
  color: var(--t-sub);
}
</style>