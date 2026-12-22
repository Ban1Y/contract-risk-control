<template>
  <div class="login-page">
    <section class="brand-panel">
      <div class="brand-grid" aria-hidden="true"></div>
      <div class="brand-orbit orbit-one" aria-hidden="true"></div>
      <div class="brand-orbit orbit-two" aria-hidden="true"></div>

      <header class="brand-top">
        <div class="brand-lockup">
          <div class="brand-mark" aria-hidden="true">
            <svg viewBox="0 0 32 32" fill="none">
              <path d="M8 5.75h10.4L24 11.3v14.95H8V5.75Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
              <path d="M18.15 5.9v5.5h5.55" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
              <path d="M11.6 15.4h7M11.6 19h4.9" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
              <path d="m19.9 21.2 1.65 1.65 3.3-3.55" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
            </svg>
          </div>
          <div class="brand-name-group">
            <span class="brand-name">合同风控</span>
            <span class="brand-name-en">CONTRACT RISK OS</span>
          </div>
        </div>
        <span class="brand-edition">ENTERPRISE EDITION</span>
      </header>

      <div class="brand-content">
        <span class="brand-kicker">FINANCE · LEGAL · RISK INTELLIGENCE</span>
        <h1 class="brand-headline">
          让每一份合同<br />
          <span>风险可见、可溯、可控</span>
        </h1>
        <p class="brand-description">
          将财务数据与合同原文置于同一审查视角，通过 AI 交叉核验，帮助团队更早识别金额异常、条款冲突与付款风险。
        </p>

        <div class="capability-grid">
          <div class="capability-item">
            <div class="capability-icon">
              <el-icon :size="18"><Files /></el-icon>
            </div>
            <div>
              <strong>双向交叉核验</strong>
              <span>发票金额与合同限额实时比对</span>
            </div>
          </div>
          <div class="capability-item">
            <div class="capability-icon">
              <el-icon :size="18"><Aim /></el-icon>
            </div>
            <div>
              <strong>条款精准溯源</strong>
              <span>风险结论关联合同原文位置</span>
            </div>
          </div>
          <div class="capability-item">
            <div class="capability-icon">
              <el-icon :size="18"><CircleCheck /></el-icon>
            </div>
            <div>
              <strong>审查闭环留痕</strong>
              <span>风险记录沉淀，支持复核追踪</span>
            </div>
          </div>
        </div>
      </div>

      <footer class="brand-footer">
        <span>财务 · 法务 · 风控一体化工作台</span>
        <span class="brand-footer-line"></span>
        <span class="brand-footer-code">CR-OS / 2026</span>
      </footer>
    </section>

    <section class="form-panel">
      <div class="form-shell">
        <div class="mobile-brand">
          <div class="brand-mark small" aria-hidden="true">
            <svg viewBox="0 0 32 32" fill="none">
              <path d="M8 5.75h10.4L24 11.3v14.95H8V5.75Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
              <path d="M18.15 5.9v5.5h5.55" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
              <path d="M11.6 15.4h7M11.6 19h4.9" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
              <path d="m19.9 21.2 1.65 1.65 3.3-3.55" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
            </svg>
          </div>
          <span>合同风控</span>
        </div>

        <div class="form-heading">
          <span class="form-eyebrow">SECURE ACCESS</span>
          <h2>登录工作台</h2>
          <p>使用企业账号进入智能合同风控系统</p>
        </div>

        <el-form
          ref="formRef"
          :model="loginForm"
          :rules="rules"
          label-position="top"
          size="large"
          class="login-form"
          @keyup.enter="handleLogin"
        >
          <el-form-item label="账号" prop="username">
            <el-input
              v-model="loginForm.username"
              placeholder="请输入用户名"
              :prefix-icon="User"
              autocomplete="username"
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="loginForm.password"
              type="password"
              placeholder="请输入登录密码"
              :prefix-icon="Lock"
              autocomplete="current-password"
              show-password
            />
          </el-form-item>

          <div class="form-assist">
            <span class="assist-note">仅限授权人员访问</span>
            <span class="assist-secure">
              <el-icon :size="12"><Lock /></el-icon>
              安全加密连接
            </span>
          </div>

          <el-form-item class="submit-item">
            <el-button type="primary" :loading="loading" class="login-btn" @click="handleLogin">
              <span>{{ loading ? '正在验证身份' : '进入工作台' }}</span>
              <el-icon v-if="!loading" :size="15"><Right /></el-icon>
            </el-button>
          </el-form-item>
        </el-form>

        <div class="register-entry">
          <span>还没有账号？</span>
          <el-button link type="primary" @click="openRegister">立即注册</el-button>
        </div>

        <div class="demo-card">
          <div class="demo-label">
            <span class="demo-dot"></span>
            演示环境
          </div>
          <div class="demo-values">
            <span>账号 <code>admin</code></span>
            <span class="demo-separator">/</span>
            <span>密码 <code>123456</code></span>
          </div>
        </div>

        <p class="form-copyright">© 2026 合同风控 · 企业内部系统</p>
      </div>
    </section>

    <el-dialog v-model="registerVisible" title="注册账号" width="440px" destroy-on-close append-to-body>
      <el-form
        ref="registerFormRef"
        :model="registerForm"
        :rules="registerRules"
        label-position="top"
        size="large"
        @keyup.enter="handleRegister"
      >
        <el-form-item label="用户名" prop="username">
          <el-input v-model="registerForm.username" placeholder="3~30 位字母、数字或下划线" autocomplete="username" />
        </el-form-item>
        <el-form-item label="真实姓名" prop="realName">
          <el-input v-model="registerForm.realName" placeholder="用于审批与报销展示" />
        </el-form-item>
        <el-form-item label="登录密码" prop="password">
          <el-input v-model="registerForm.password" type="password" show-password placeholder="至少 6 位" autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="registerForm.confirmPassword" type="password" show-password placeholder="请再次输入密码" autocomplete="new-password" />
        </el-form-item>
        <el-alert
          title="自助注册默认为「普通用户」角色，如需财务、法务或管理员权限，请联系管理员在用户管理中分配。"
          type="info"
          :closable="false"
          show-icon
        />
      </el-form>
      <template #footer>
        <el-button @click="registerVisible = false">取消</el-button>
        <el-button type="primary" :loading="registerLoading" @click="handleRegister">提交注册</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Right, Files, Aim, CircleCheck } from '@element-plus/icons-vue'
import type { FormInstance, FormRules } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { registerApi } from '@/api/auth'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)

const loginForm = reactive({
  username: '',
  password: ''
})

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 2, message: '用户名至少2个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 4, message: '密码至少4个字符', trigger: 'blur' }
  ]
}

const registerVisible = ref(false)
const registerLoading = ref(false)
const registerFormRef = ref<FormInstance>()
const registerForm = reactive({
  username: '',
  realName: '',
  password: '',
  confirmPassword: ''
})

const registerRules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{3,30}$/, message: '用户名需为 3~30 位字母、数字或下划线', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度需为 6~64 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== registerForm.password) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

function openRegister() {
  registerForm.username = ''
  registerForm.realName = ''
  registerForm.password = ''
  registerForm.confirmPassword = ''
  registerVisible.value = true
}

async function handleRegister() {
  if (!registerFormRef.value) return
  const valid = await registerFormRef.value.validate().catch(() => false)
  if (!valid) return

  registerLoading.value = true
  try {
    await registerApi({
      username: registerForm.username.trim(),
      password: registerForm.password,
      realName: registerForm.realName.trim()
    })
    ElMessage.success('注册成功，请使用新账号登录')
    loginForm.username = registerForm.username.trim()
    loginForm.password = ''
    registerVisible.value = false
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    registerLoading.value = false
  }
}

async function handleLogin() {
  if (!formRef.value) return

  await formRef.value.validate(async (valid) => {
    if (!valid) return

    loading.value = true
    try {
      await userStore.login({
        username: loginForm.username,
        password: loginForm.password
      })
      ElMessage.success('登录成功')
      const redirect = (route.query.redirect as string) || '/dashboard'
      router.push(redirect)
    } catch {
      ElMessage.error('登录失败，请检查用户名和密码')
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.register-entry {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin: -6px 0 16px;
  color: var(--text-muted, #64748b);
  font-size: 12px;
}

.login-page {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(440px, 0.85fr);
  width: 100%;
  min-height: 100vh;
  overflow: hidden;
  background: #f7f9fc;
}

.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  overflow: hidden;
  padding: 34px 54px 30px;
  color: #ffffff;
  background:
    radial-gradient(circle at 82% 24%, rgba(20, 184, 166, 0.2), transparent 28%),
    radial-gradient(circle at 12% 92%, rgba(37, 99, 235, 0.12), transparent 34%),
    linear-gradient(145deg, #081525 0%, #0a1a2d 52%, #071321 100%);
}

.brand-grid {
  position: absolute;
  inset: 0;
  opacity: 0.36;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.075) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.075) 1px, transparent 1px);
  background-size: 54px 54px;
  mask-image: linear-gradient(to bottom right, #000 0%, transparent 72%);
}

.brand-orbit {
  position: absolute;
  border: 1px solid rgba(94, 234, 212, 0.09);
  border-radius: 50%;
  pointer-events: none;
}

.orbit-one {
  top: -160px;
  right: -180px;
  width: 620px;
  height: 620px;
}

.orbit-two {
  top: -60px;
  right: -80px;
  width: 400px;
  height: 400px;
  border-color: rgba(94, 234, 212, 0.06);
}

.brand-top,
.brand-content,
.brand-footer {
  position: relative;
  z-index: 1;
}

.brand-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}

.brand-lockup {
  display: flex;
  align-items: center;
  gap: 12px;
}

.brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  color: #d6fffa;
  background: linear-gradient(145deg, rgba(20, 184, 166, 0.26), rgba(13, 148, 136, 0.09));
  border: 1px solid rgba(94, 234, 212, 0.26);
  border-radius: 12px;
}

.brand-mark svg {
  width: 28px;
  height: 28px;
}

.brand-mark.small {
  width: 34px;
  height: 34px;
  border-radius: 10px;
}

.brand-mark.small svg {
  width: 23px;
  height: 23px;
}

.brand-name-group {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.brand-name {
  color: #f4fbfb;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.05em;
}

.brand-name-en {
  color: #5d7b8c;
  font-family: var(--font-mono);
  font-size: 8px;
  font-weight: 600;
  letter-spacing: 0.18em;
}

.brand-edition {
  color: #4d687b;
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 600;
  letter-spacing: 0.14em;
}

.brand-content {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  max-width: 680px;
  padding: 48px 0 56px;
}

.brand-kicker {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  margin-bottom: 22px;
  color: #5eead4;
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 600;
  letter-spacing: 0.18em;
}

.brand-kicker::before {
  width: 24px;
  height: 1px;
  background: rgba(94, 234, 212, 0.56);
  content: "";
}

.brand-headline {
  margin: 0;
  color: #f8fbfd;
  font-size: clamp(36px, 4vw, 56px);
  font-weight: 700;
  letter-spacing: -0.045em;
  line-height: 1.2;
}

.brand-headline span {
  color: #7ddbd1;
}

.brand-description {
  max-width: 540px;
  margin: 24px 0 0;
  color: #8da3b5;
  font-size: 14px;
  line-height: 1.85;
}

.capability-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-top: 42px;
}

.capability-item {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 16px 14px;
  background: rgba(148, 163, 184, 0.045);
  border: 1px solid rgba(148, 163, 184, 0.1);
  border-radius: 13px;
  backdrop-filter: blur(8px);
}

.capability-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  color: #5eead4;
  background: rgba(20, 184, 166, 0.1);
  border: 1px solid rgba(94, 234, 212, 0.12);
  border-radius: 9px;
}

.capability-item strong {
  display: block;
  margin-bottom: 5px;
  color: #dce8ef;
  font-size: 12px;
  font-weight: 600;
}

.capability-item span {
  display: block;
  color: #6e8798;
  font-size: 10px;
  line-height: 1.55;
}

.brand-footer {
  display: flex;
  align-items: center;
  gap: 14px;
  color: #4e687a;
  font-size: 10px;
  letter-spacing: 0.03em;
}

.brand-footer-line {
  width: 42px;
  height: 1px;
  background: rgba(148, 163, 184, 0.18);
}

.brand-footer-code {
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.12em;
}

.form-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 42px;
  background:
    radial-gradient(circle at 100% 0%, rgba(13, 148, 136, 0.06), transparent 28%),
    #f7f9fc;
}

.form-shell {
  width: min(100%, 400px);
  padding: 8px 0;
  animation: form-in 0.48s 0.08s ease both;
}

@keyframes form-in {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: translateY(0); }
}

.mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 34px;
  color: var(--text-strong);
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.mobile-brand .brand-mark {
  color: var(--brand-700);
  background: var(--brand-50);
  border-color: #cce8e4;
}

.form-heading {
  margin-bottom: 34px;
}

.form-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  color: var(--brand-700);
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.16em;
}

.form-eyebrow::before {
  width: 18px;
  height: 2px;
  background: var(--brand-600);
  border-radius: 2px;
  content: "";
}

.form-heading h2 {
  margin: 0;
  color: var(--text-strong);
  font-size: 30px;
  font-weight: 700;
  letter-spacing: -0.04em;
}

.form-heading p {
  margin: 10px 0 0;
  color: var(--text-muted);
  font-size: 13px;
  line-height: 1.7;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

.login-form :deep(.el-form-item__label) {
  height: auto;
  margin-bottom: 8px;
  color: var(--text-main);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.4;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 46px;
  padding: 1px 14px;
  background: #ffffff;
  border-radius: 10px;
  box-shadow: 0 0 0 1px var(--line-strong) inset;
}

.login-form :deep(.el-input__inner) {
  font-size: 14px;
}

.login-form :deep(.el-input__prefix) {
  color: #94a3b8;
}

.form-assist {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin: -4px 1px 20px;
}

.assist-note {
  color: var(--text-subtle);
  font-size: 10px;
}

.assist-secure {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--brand-700);
  font-size: 10px;
  font-weight: 600;
}

.submit-item {
  margin-bottom: 22px;
}

.login-btn {
  width: 100%;
  height: 46px;
  gap: 8px;
  border-radius: 10px;
  font-size: 14px;
  letter-spacing: 0.02em;
}

.demo-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  background: #f1f7f7;
  border: 1px solid #dcece9;
  border-radius: 10px;
}

.demo-label {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #51716e;
  font-size: 11px;
  font-weight: 600;
}

.demo-dot {
  width: 5px;
  height: 5px;
  background: var(--brand-500);
  border-radius: 50%;
}

.demo-values {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--text-subtle);
  font-size: 10px;
}

.demo-values code {
  padding: 2px 6px;
  color: var(--brand-800);
  background: #ffffff;
  border: 1px solid #dce9e7;
  border-radius: 5px;
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 600;
}

.demo-separator {
  color: #c4d2d0;
}

.form-copyright {
  margin: 36px 0 0;
  color: var(--text-subtle);
  font-size: 10px;
  text-align: center;
  letter-spacing: 0.02em;
}

@media (max-width: 1100px) {
  .login-page {
    grid-template-columns: minmax(0, 1fr) minmax(400px, 0.9fr);
  }

  .brand-panel {
    padding: 30px 36px 28px;
  }

  .capability-grid {
    grid-template-columns: 1fr;
    max-width: 320px;
  }

  .brand-description {
    max-width: 440px;
  }
}

@media (max-width: 860px) {
  .login-page {
    display: block;
    min-height: 100vh;
  }

  .brand-panel {
    display: none;
  }

  .form-panel {
    min-height: 100vh;
    padding: 32px 24px;
  }

  .mobile-brand {
    display: flex;
  }
}

@media (max-width: 480px) {
  .form-heading h2 {
    font-size: 26px;
  }

  .demo-card {
    align-items: flex-start;
    flex-direction: column;
    gap: 8px;
  }
}
</style>
