<template>
  <div class="pdf-viewer">
    <div class="pdf-toolbar">
      <div class="toolbar-left">
        <span class="toolbar-title">合同原文</span>
        <el-tag v-if="totalPages > 0" size="small" type="info" effect="plain">
          {{ totalPages }} 页
        </el-tag>
      </div>
      <div class="toolbar-right">
        <el-tooltip content="新窗口打开" placement="bottom">
          <el-button size="small" @click="openInNewTab" circle :disabled="!props.url">
            <el-icon><Link /></el-icon>
          </el-button>
        </el-tooltip>
        <el-tooltip content="下载文件" placement="bottom">
          <el-button size="small" @click="handleDownload" circle :disabled="!props.url">
            <el-icon><Download /></el-icon>
          </el-button>
        </el-tooltip>
      </div>
    </div>

    <div class="pdf-body" ref="bodyRef">
      <div v-if="!props.url" class="pdf-empty">
        <el-empty description="请选择合同文档" />
      </div>

      <div v-else class="pdf-content">
        <VuePdfEmbed
          :key="forceReloadKey"
          :source="pdfSourceConfig"
          :scale="scale"
          text-layer
          annotation-layer
          @loaded="onLoaded"
          @loading-failed="onLoadingFailed"
          @rendered="onRendered"
          @rendering-failed="onRenderingFailed"
        />
      </div>

      <div v-if="isLoading" class="pdf-loading">
        <el-icon class="loading-spinner" :size="40"><Loading /></el-icon>
        <p>正在加载文档...</p>
        <p class="loading-hint" v-if="loadingSeconds > 5">文件较大，请耐心等待...</p>
      </div>

      <div v-if="loadError" class="pdf-error">
        <el-result icon="error" title="文档加载失败" :sub-title="loadError">
          <template #extra>
            <el-button type="primary" @click="retryLoad">重新加载</el-button>
            <el-button @click="handleDownload">下载文件</el-button>
            <el-button @click="openInNewTab">新窗口打开</el-button>
          </template>
        </el-result>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onBeforeUnmount } from 'vue'
// essential 构建不内嵌 pdfjs，与下方 workerSrc 配置共用同一份 pdfjs-dist 实例
import VuePdfEmbed from 'vue-pdf-embed/dist/index.essential.mjs'
import * as pdfjsLib from 'pdfjs-dist/legacy/build/pdf.mjs'
import 'vue-pdf-embed/dist/styles/annotationLayer.css'
import 'vue-pdf-embed/dist/styles/textLayer.css'
import { ElMessage } from 'element-plus'
import { Link, Download, Loading } from '@element-plus/icons-vue'

// 使用本地依赖中的 worker（由 Vite 打包为静态资源），避免依赖外部 CDN 导致加载卡死
pdfjsLib.GlobalWorkerOptions.workerSrc = new URL(
  'pdfjs-dist/legacy/build/pdf.worker.mjs',
  import.meta.url
).toString()

const PDFJS_VERSION = pdfjsLib.version
const CMAP_URL = `https://unpkg.com/pdfjs-dist@${PDFJS_VERSION}/cmaps/`
const CMAP_PACKED = true

const props = withDefaults(defineProps<{
  url?: string
}>(), {
  url: ''
})

const emit = defineEmits<{
  (e: 'loaded', totalPages: number): void
}>()

const isLoading = ref(false)
const loadError = ref('')
const totalPages = ref(0)
const scale = ref(1.2)
const loadingSeconds = ref(0)
const loadingTimer = ref<number | null>(null)
const forceReloadKey = ref(0)
const bodyRef = ref<HTMLElement | null>(null)

function toProxyUrl(url: string): string {
  const isPresigned = url.includes('X-Amz-Signature') || url.includes('X-Amz-Algorithm')
  if (isPresigned && url.includes('localhost:9000')) {
    try {
      const urlObj = new URL(url)
      return `/minio${urlObj.pathname}${urlObj.search}`
    } catch {
      return url
    }
  }
  if (url.includes('localhost:9000')) {
    return url.replace(/https?:\/\/localhost:9000/, '/minio')
  }
  return url
}

const pdfSourceConfig = computed(() => {
  if (!props.url) {
    return null
  }

  const url = toProxyUrl(props.url)

  return {
    url: url,
    cMapUrl: CMAP_URL,
    cMapPacked: CMAP_PACKED,
  }
})

watch(() => props.url, (newUrl, oldUrl) => {
  if (newUrl && newUrl !== oldUrl) {
    startLoading()
  } else if (!newUrl) {
    clearDocument()
  }
}, { immediate: true })

function startLoading() {
  isLoading.value = true
  loadError.value = ''
  totalPages.value = 0
  forceReloadKey.value++
  startLoadingTimer()
}

function clearDocument() {
  isLoading.value = false
  loadError.value = ''
  totalPages.value = 0
  stopLoadingTimer()
}

function startLoadingTimer() {
  loadingSeconds.value = 0
  
  if (loadingTimer.value) {
    clearInterval(loadingTimer.value)
    loadingTimer.value = null
  }
  
  loadingTimer.value = window.setInterval(() => {
    loadingSeconds.value++
    
    if (loadingSeconds.value >= 60) {
      stopLoadingTimer()
      isLoading.value = false
      loadError.value = '文档加载超时，建议下载后本地查看'
      ElMessage.warning('PDF 加载超时，建议下载文件')
    }
  }, 1000)
}

function stopLoadingTimer() {
  if (loadingTimer.value) {
    clearInterval(loadingTimer.value)
    loadingTimer.value = null
  }
}

function onLoaded(pdfDoc: any) {
  isLoading.value = false
  stopLoadingTimer()
  
  if (pdfDoc && pdfDoc.numPages) {
    totalPages.value = pdfDoc.numPages
    emit('loaded', totalPages.value)
    ElMessage.success('PDF 加载成功')
  }
}

function onLoadingFailed(err: any) {
  isLoading.value = false
  stopLoadingTimer()
  
  const errStr = String(err)
  let errorMsg = '文档加载失败，请检查文件格式或网络配置'
  
  if (errStr.includes('403') || errStr.includes('Forbidden')) {
    errorMsg = '文件访问被拒绝（403），预签名 URL 可能已过期'
  } else if (errStr.includes('404') || errStr.includes('Not Found')) {
    errorMsg = '文件不存在（404）'
  } else if (errStr.includes('Failed to fetch') || errStr.includes('NetworkError')) {
    errorMsg = '网络错误，请检查网络连接'
  } else if (errStr.includes('CORS') || errStr.includes('cross-origin')) {
    errorMsg = '跨域请求被拦截（CORS）'
  } else if (errStr.includes('Invalid PDF') || errStr.includes('Missing PDF')) {
    errorMsg = 'PDF 文件损坏或格式不正确'
  }
  
  loadError.value = errorMsg
  ElMessage.error(errorMsg)
}

function onRendered() {
}

function onRenderingFailed(_err: any) {
  ElMessage.error('PDF 渲染失败')
}

function retryLoad() {
  if (props.url) {
    startLoading()
  }
}

function handleDownload() {
  if (!props.url) return
  const url = toProxyUrl(props.url)
  const link = document.createElement('a')
  link.href = url
  link.download = 'contract.pdf'
  link.target = '_blank'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  ElMessage.success('开始下载文件')
}

function openInNewTab() {
  if (!props.url) return
  const url = toProxyUrl(props.url)
  window.open(url, '_blank')
}

/**
 * 滚动到指定页并短暂高亮，用于风控风险项 → 合同原文的锚点定位。
 * 返回是否成功定位（页码越界或文档未渲染时返回 false）。
 */
function scrollToPage(page: number): boolean {
  const container = bodyRef.value
  if (!container || !page || page < 1) return false

  const pageNodes = container.querySelectorAll<HTMLElement>('.vue-pdf-embed__page')
  const nodes = pageNodes.length
    ? Array.from(pageNodes)
    : Array.from(container.querySelectorAll<HTMLElement>('.vue-pdf-embed > div'))

  const target = nodes[page - 1]
  if (!target) return false

  target.scrollIntoView({ behavior: 'smooth', block: 'center' })
  target.classList.add('pdf-page-highlight')
  window.setTimeout(() => target.classList.remove('pdf-page-highlight'), 2400)
  return true
}

onBeforeUnmount(() => {
  stopLoadingTimer()
})

defineExpose({
  totalPages,
  scale,
  scrollToPage
})
</script>

<style scoped>
.pdf-viewer {
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
  background: #eef2f7;
}

.pdf-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 46px;
  padding: 0 16px;
  flex-shrink: 0;
  background: #fbfcfd;
  border-bottom: 1px solid var(--line);
}

.toolbar-left {
  display: flex;
  align-items: center;
  gap: 9px;
}

.toolbar-title {
  color: var(--text-main);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.01em;
}

.toolbar-left :deep(.el-tag) {
  font-family: var(--font-mono);
  font-size: 8px;
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 5px;
}

.toolbar-right :deep(.el-button) {
  min-height: 30px;
  width: 30px;
  height: 30px;
  color: var(--text-muted);
  background: #ffffff;
  border-color: var(--line);
  box-shadow: none;
}

.toolbar-right :deep(.el-button:hover) {
  color: var(--brand-700);
  background: var(--brand-50);
  border-color: #cde8e4;
  transform: none;
}

.pdf-body {
  position: relative;
  display: flex;
  flex: 1;
  justify-content: center;
  overflow: auto;
  background:
    linear-gradient(rgba(148, 163, 184, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.06) 1px, transparent 1px),
    #eef2f7;
  background-size: 24px 24px;
}

.pdf-loading {
  position: absolute;
  inset: 0;
  z-index: 3;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  color: var(--text-muted);
  font-size: 11px;
  background: rgba(238, 242, 247, 0.86);
  backdrop-filter: blur(2px);
}

.loading-spinner {
  color: var(--brand-600);
  animation: spin 1.2s linear infinite;
}

.loading-hint {
  color: var(--warning);
  font-size: 10px;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.pdf-error {
  position: absolute;
  inset: 0;
  z-index: 4;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
  background: #eef2f7;
}

.pdf-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
}

.pdf-content {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  padding: 22px 0;
}

.pdf-content :deep(.vue-pdf-embed) {
  background: #ffffff;
  border-radius: 3px;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.12);
}

.pdf-content :deep(.pdf-page-highlight),
.pdf-content :deep(.vue-pdf-embed__page.pdf-page-highlight) {
  outline: 2px solid #d99414;
  outline-offset: 2px;
  box-shadow: 0 0 0 5px rgba(217, 148, 20, 0.18);
  transition: outline-color 0.2s ease, box-shadow 0.2s ease;
}
</style>
