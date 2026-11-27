<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">平台登录确认</h2>
        <p class="page-desc">
          采集公开笔记前，请先在对应平台的官方页面或官方 App 中完成扫码登录。
          本页只记录当前商家账号是否已确认完成登录，以及确认时间；不代替官方登录，也不会保存平台账号名、密码、令牌或 cookie。
          平台可能因异常登录或自动访问而风控。若官方页面仍无法浏览，应停下并记录当时情况，不要绕过拦截。
        </p>
      </div>
    </div>

    <el-alert type="info" :closable="false" show-icon class="notice">
      <template #title>
        扫码必须在官方页面或官方 App 中完成。本系统不会嵌入官方登录页，也不会检测或读取平台登录会话。
        「已确认」只表示你在本页点过确认，不代表已经探测到平台登录状态。
      </template>
    </el-alert>

    <div class="platform-grid">
      <div v-for="item in platforms" :key="item.id" class="card platform-card">
        <div class="card-top">
          <div>
            <div class="card-title" style="margin-bottom: 0">{{ item.name }}</div>
            <p class="card-desc">{{ item.summary }}</p>
          </div>
          <span class="pill" :class="statusOf(item.id).confirmed ? 'brand' : 'gray'">
            {{ statusOf(item.id).confirmed ? '已确认' : '未确认' }}
          </span>
        </div>

        <div class="status-line">
          <template v-if="statusOf(item.id).confirmed">
            确认时间：{{ statusOf(item.id).confirmedAt }}（上海时间）
          </template>
          <template v-else>
            尚未确认。完成官方登录后，再回来点击下方确认按钮。
          </template>
        </div>

        <p class="detail">{{ item.detail }}</p>

        <div class="card-actions">
          <el-button v-if="item.officialUrl" type="primary" @click="openOfficial(item.officialUrl)">
            打开官方登录页
          </el-button>
          <el-button type="primary" plain @click="confirmLogin(item)">
            {{ item.confirmLabel }}
          </el-button>
          <el-button :disabled="!statusOf(item.id).confirmed" @click="clearConfirm(item)">
            清除确认
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const STORAGE_PREFIX = 'topic_platform_login_confirm:'

const auth = useAuthStore()

const platforms = [
  {
    id: 'xiaohongshu',
    name: '小红书',
    officialUrl: 'https://www.xiaohongshu.com/',
    confirmLabel: '我已完成扫码登录',
    summary: '通过小红书官方网站或官方 App 扫码登录。',
    detail: '点击「打开官方登录页」会在新标签打开小红书官方首页。请在官方页面或官方 App 中完成扫码，不要在本系统内输入平台账号或密码。本页只做确认与状态记录，不代替官方登录。登录后仍可能因风控看不到正文或互动数。'
  },
  {
    id: 'douyin',
    name: '抖音',
    officialUrl: 'https://www.douyin.com/',
    confirmLabel: '我已完成扫码登录',
    summary: '通过抖音官方网站或官方 App 扫码登录。',
    detail: '点击「打开官方登录页」会在新标签打开抖音官方首页。请在官方页面或官方 App 中完成扫码。本页只做确认与状态记录，不代替官方登录，也不会保存平台 cookie。部分页面即使登录后，仍可能只在真实浏览器会话中才显示正文。'
  },
  {
    id: 'weixin-channels',
    name: '视频号',
    officialUrl: '',
    confirmLabel: '我已在微信内完成登录',
    summary: '目前没有可靠的官方网页扫码登录入口。',
    detail: '视频号内容主要在微信内访问，本系统未找到可稳定使用的官方网页扫码登录页，因此不提供「打开官方登录页」按钮，以免指向不准确的地址。请在微信内打开公开的视频号页面并完成登录。本页同样只记录你是否已确认完成登录，不代替微信登录，也不能保证随后一定能看到可见正文。'
  }
]

const records = reactive(loadRecords())

const storageKey = computed(() => {
  const user = auth.user
  const id = user?.id ?? user?.username
  return id != null && id !== '' ? `${STORAGE_PREFIX}${id}` : ''
})

function emptyRecords() {
  return {
    xiaohongshu: null,
    douyin: null,
    'weixin-channels': null
  }
}

function loadRecords() {
  const user = auth.user
  const id = user?.id ?? user?.username
  if (id == null || id === '') return emptyRecords()
  try {
    const raw = localStorage.getItem(`${STORAGE_PREFIX}${id}`)
    if (!raw) return emptyRecords()
    const parsed = JSON.parse(raw)
    return {
      xiaohongshu: sanitizeRecord(parsed.xiaohongshu),
      douyin: sanitizeRecord(parsed.douyin),
      'weixin-channels': sanitizeRecord(parsed['weixin-channels'])
    }
  } catch (e) {
    return emptyRecords()
  }
}

function sanitizeRecord(value) {
  if (!value || typeof value !== 'object') return null
  const confirmedAt = typeof value.confirmedAt === 'string' ? value.confirmedAt.trim() : ''
  if (!confirmedAt) return null
  return { confirmedAt }
}

function persist() {
  if (!storageKey.value) {
    ElMessage.warning('请先登录本系统后再确认')
    return
  }
  const payload = {
    xiaohongshu: records.xiaohongshu,
    douyin: records.douyin,
    'weixin-channels': records['weixin-channels']
  }
  localStorage.setItem(storageKey.value, JSON.stringify(payload))
}

function statusOf(id) {
  const record = records[id]
  return {
    confirmed: Boolean(record?.confirmedAt),
    confirmedAt: record?.confirmedAt || ''
  }
}

function formatShanghaiNow() {
  const parts = new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false
  }).formatToParts(new Date())
  const get = (type) => parts.find((part) => part.type === type)?.value || ''
  return `${get('year')}-${get('month')}-${get('day')} ${get('hour')}:${get('minute')}:${get('second')}`
}

function openOfficial(url) {
  window.open(url, '_blank', 'noopener,noreferrer')
}

function confirmLogin(item) {
  records[item.id] = { confirmedAt: formatShanghaiNow() }
  persist()
  ElMessage.success(`已记录你对「${item.name}」的登录确认。这不代表系统已检测到平台会话。`)
}

async function clearConfirm(item) {
  try {
    await ElMessageBox.confirm(
      `清除后，「${item.name}」将恢复为未确认。本系统本来就不保存该平台的账号或 cookie，清除的只是本页的确认记录。`,
      '清除确认',
      { type: 'warning', confirmButtonText: '清除', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  records[item.id] = null
  persist()
  ElMessage.success(`已清除「${item.name}」的确认记录`)
}
</script>

<style scoped>
.notice { margin-bottom: 18px; }

.platform-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  align-items: stretch;
}

.platform-card {
  display: flex;
  flex-direction: column;
  min-height: 100%;
  padding: 22px 22px 18px;
}

.card-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.card-desc {
  margin: 8px 0 0;
  font-size: 12.5px;
  color: var(--muted);
  line-height: 1.7;
}

.status-line {
  margin-top: 14px;
  font-size: 12.5px;
  color: var(--ink-soft);
  background: #f7faf8;
  border-radius: 8px;
  padding: 9px 12px;
}

.detail {
  margin: 12px 0 0;
  font-size: 12.5px;
  color: var(--ink-soft);
  line-height: 1.8;
  flex: 1;
}

.card-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 18px;
}

@media (max-width: 1100px) {
  .platform-grid { grid-template-columns: 1fr; }
}
</style>
