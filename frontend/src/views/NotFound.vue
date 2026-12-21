<template>
  <div class="not-found-page">
    <div class="page-grid" aria-hidden="true"></div>
    <div class="page-glow" aria-hidden="true"></div>

    <header class="not-found-header">
      <div class="brand-lockup">
        <span class="brand-mark" aria-hidden="true">
          <svg viewBox="0 0 32 32" fill="none">
            <path d="M8 5.75h10.4L24 11.3v14.95H8V5.75Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
            <path d="M18.15 5.9v5.5h5.55" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
            <path d="M11.6 15.4h7M11.6 19h4.9" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
            <path d="m19.9 21.2 1.65 1.65 3.3-3.55" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </span>
        <div class="brand-copy">
          <span>合同风控</span>
          <small>CONTRACT RISK OS</small>
        </div>
      </div>
      <span class="header-code">ERROR / 404</span>
    </header>

    <main class="not-found-main">
      <div class="error-visual" aria-hidden="true">
        <span class="error-code">404</span>
        <div class="document-card">
          <span class="document-fold"></span>
          <span class="document-line long"></span>
          <span class="document-line"></span>
          <span class="document-line short"></span>
          <span class="document-check">
            <svg viewBox="0 0 20 20" fill="none">
              <path d="m5.5 10.2 3 3 6-6.2" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" />
            </svg>
          </span>
        </div>
      </div>

      <span class="error-eyebrow">PAGE NOT FOUND</span>
      <h1>这份页面没有找到</h1>
      <p>链接可能已经失效，或页面已被移动。你可以返回首页，继续查看合同、发票与风险审查任务。</p>

      <div class="error-actions">
        <el-button type="primary" @click="goHome">
          <el-icon><HomeFilled /></el-icon>
          返回首页
        </el-button>
        <el-button @click="goBack">
          <el-icon><ArrowLeft /></el-icon>
          返回上一页
        </el-button>
      </div>
    </main>

    <footer class="not-found-footer">
      <span>合同风控 · 企业风险控制工作台</span>
      <span class="footer-dot"></span>
      <span class="footer-code">SYSTEM / ONLINE</span>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { HomeFilled, ArrowLeft } from '@element-plus/icons-vue'

const router = useRouter()

function goHome() {
  router.push('/dashboard')
}

function goBack() {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push('/dashboard')
  }
}
</script>

<style scoped>
.not-found-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  min-height: 100vh;
  overflow: hidden;
  padding: 32px 40px 24px;
  background:
    radial-gradient(circle at 50% 30%, rgba(13, 148, 136, 0.07), transparent 32%),
    #f5f8fb;
}

.page-grid {
  position: absolute;
  inset: 0;
  opacity: 0.55;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.07) 1px, transparent 1px);
  background-size: 58px 58px;
  mask-image: radial-gradient(circle at 50% 42%, #000 0%, transparent 66%);
}

.page-glow {
  position: absolute;
  top: 26%;
  left: 50%;
  width: 520px;
  height: 520px;
  background: radial-gradient(circle, rgba(20, 184, 166, 0.08), transparent 64%);
  border-radius: 50%;
  transform: translate(-50%, -50%);
  pointer-events: none;
}

.not-found-header {
  position: absolute;
  top: 0;
  right: 0;
  left: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 76px;
  padding: 0 42px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.15);
}

.brand-lockup {
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: var(--brand-700);
  background: #ffffff;
  border: 1px solid #dcebe9;
  border-radius: 10px;
  box-shadow: 0 4px 12px rgba(15, 118, 110, 0.06);
}

.brand-mark svg {
  width: 24px;
  height: 24px;
}

.brand-copy {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.brand-copy span {
  color: var(--text-strong);
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.brand-copy small {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 7px;
  letter-spacing: 0.14em;
}

.header-code {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 600;
  letter-spacing: 0.14em;
}

.not-found-main {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  flex-direction: column;
  max-width: 560px;
  text-align: center;
}

.error-visual {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 310px;
  height: 164px;
  margin-bottom: 12px;
}

.error-code {
  color: #dbe5ee;
  font-family: var(--font-mono);
  font-size: 140px;
  font-weight: 700;
  letter-spacing: -0.1em;
  line-height: 1;
}

.document-card {
  position: absolute;
  top: 24px;
  right: 44px;
  width: 88px;
  height: 112px;
  padding: 23px 13px 12px;
  background: #ffffff;
  border: 1px solid #dce6ee;
  border-radius: 8px;
  box-shadow: 0 20px 45px rgba(15, 23, 42, 0.11);
  transform: rotate(7deg);
}

.document-fold {
  position: absolute;
  top: -1px;
  right: -1px;
  width: 24px;
  height: 24px;
  background: #edf4f5;
  border-bottom: 1px solid #dce6ee;
  border-left: 1px solid #dce6ee;
  border-radius: 0 8px 0 6px;
}

.document-line {
  display: block;
  width: 80%;
  height: 4px;
  margin-bottom: 8px;
  background: #dfe8f0;
  border-radius: 3px;
}

.document-line.long { width: 100%; }
.document-line.short { width: 54%; }

.document-check {
  position: absolute;
  right: 10px;
  bottom: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 27px;
  height: 27px;
  color: #ffffff;
  background: var(--brand-700);
  border-radius: 50%;
  box-shadow: 0 5px 12px rgba(15, 118, 110, 0.22);
}

.document-check svg {
  width: 15px;
  height: 15px;
}

.error-eyebrow {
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

.error-eyebrow::before {
  width: 18px;
  height: 2px;
  background: var(--brand-600);
  border-radius: 2px;
  content: "";
}

.not-found-main h1 {
  margin: 0;
  color: var(--text-strong);
  font-size: 32px;
  font-weight: 700;
  letter-spacing: -0.04em;
}

.not-found-main p {
  max-width: 460px;
  margin: 13px 0 26px;
  color: var(--text-muted);
  font-size: 13px;
  line-height: 1.8;
}

.error-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.not-found-footer {
  position: absolute;
  right: 42px;
  bottom: 26px;
  left: 42px;
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--text-subtle);
  font-size: 9px;
}

.footer-dot {
  width: 3px;
  height: 3px;
  background: #c4ced9;
  border-radius: 50%;
}

.footer-code {
  font-family: var(--font-mono);
  font-size: 8px;
  letter-spacing: 0.12em;
}

@media (max-width: 640px) {
  .not-found-page {
    padding: 24px 22px;
  }

  .not-found-header {
    height: 66px;
    padding: 0 22px;
  }

  .header-code {
    display: none;
  }

  .error-visual {
    transform: scale(0.82);
    margin-bottom: 0;
  }

  .not-found-main h1 {
    font-size: 26px;
  }

  .error-actions {
    flex-direction: column;
    width: 100%;
  }

  .error-actions :deep(.el-button) {
    width: 100%;
    margin-left: 0;
  }

  .not-found-footer {
    right: 22px;
    bottom: 18px;
    left: 22px;
    justify-content: center;
  }
}
</style>
