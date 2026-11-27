<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">智能助手</h2>
        <p class="page-desc">
          用一句话描述，或上传营销截图识别文字后，助手会把它拆成登记字段或调取条件。
          解析结果只是草稿，确认后才进入原来的登记与调取流程；效果指数与检索排序仍由固定规则计算。
          截图上的点赞、收藏、评论不会自动写入回流。
        </p>
      </div>
      <div class="status-box">
        <span class="pill" :class="statusClass">{{ statusText }}</span>
        <span class="status-note">{{ statusMessage }}</span>
      </div>
    </div>

    <el-alert type="info" :closable="false" show-icon class="login-hint">
      <template #title>
        采集公开笔记前，建议先
        <router-link to="/platform-login">完成平台登录确认</router-link>
        。扫码在官方页面或官方 App 中完成；本系统只记录确认状态，不代替平台登录，也无法绕过平台拦截。
      </template>
    </el-alert>

    <div class="agent-tabs">
      <button class="agent-tab" :class="{ active: tab === 'topic' }" @click="tab = 'topic'">
        <strong>智能登记</strong>
        <span>把描述整理成选题字段</span>
      </button>
      <button class="agent-tab" :class="{ active: tab === 'retrieval' }" @click="tab = 'retrieval'">
        <strong>智能调取</strong>
        <span>把需求整理成检索条件</span>
      </button>
    </div>

    <div v-show="tab === 'topic'" class="agent-layout">
      <div class="card input-card">
        <div class="card-title" style="margin-bottom: 12px">描述这条选题</div>

        <div class="upload-block" @paste="onPasteShot">
          <div class="upload-label">也可以上传营销截图识别文字（只识别，不会自动入库）</div>
          <el-upload
            class="shot-uploader"
            drag
            :auto-upload="false"
            :show-file-list="false"
            accept=".png,.jpg,.jpeg,.webp,.bmp,image/png,image/jpeg,image/webp,image/bmp"
            :on-change="onShotChange"
          >
            <div v-if="shotPreview" class="shot-preview-wrap">
              <img :src="shotPreview" alt="待识别截图" class="shot-preview" />
              <div class="shot-name">{{ shotName }}</div>
            </div>
            <div v-else class="shot-placeholder">
              将截图拖到此处，或点击选择。也支持在本区域粘贴截图。
            </div>
          </el-upload>
          <div class="upload-actions">
            <el-button :disabled="!shotFile" :loading="ocrLoading" @click="recognizeShot">识别截图文字</el-button>
            <el-button v-if="shotFile || ocrResult" @click="clearShot">清除截图</el-button>
          </div>
          <p class="hint" style="margin-top: 8px">只接受你自己上传的 PNG / JPG / WEBP / BMP，不会去平台抓取。单张不超过 6 MB。</p>
        </div>

        <div v-if="ocrResult" class="ocr-box">
          <div class="ocr-head">
            <span>识别原文（{{ ocrResult.charCount }} 字）</span>
            <span v-if="ocrResult.truncated" class="ocr-warn">已超出 {{ ocrResult.maxInputChars }} 字上限，后面的文字没有交给模型</span>
          </div>
          <pre class="ocr-text">{{ ocrResult.text || '（没有识别出文字）' }}</pre>
          <el-alert
            v-if="ocrResult.truncated"
            type="warning"
            :closable="false"
            show-icon
            :title="ocrResult.truncationNote"
            style="margin-top: 8px"
          />
          <div v-if="ocrResult.likesCandidate != null || ocrResult.favoritesCandidate != null || ocrResult.commentsCandidate != null" class="ocr-eng">
            <div class="ocr-eng-title">截图中读到的互动数字（仅供核对，不写入回流）</div>
            <div class="ocr-eng-row">
              <span>点赞：{{ formatCandidate(ocrResult.likesCandidate) }}</span>
              <span>收藏：{{ formatCandidate(ocrResult.favoritesCandidate) }}</span>
              <span>评论：{{ formatCandidate(ocrResult.commentsCandidate) }}</span>
            </div>
            <p v-if="ocrResult.engagementNote">{{ ocrResult.engagementNote }}</p>
          </div>
          <p v-else-if="ocrResult.engagementNote" class="ocr-eng-note">{{ ocrResult.engagementNote }}</p>
        </div>

        <el-input v-model="topicText" type="textarea" :rows="7" maxlength="1000" show-word-limit
                  placeholder="如：给这款加绒卫衣登记一个选题，抖音，服装配饰，1万-10万粉，通勤穿搭场景，痛点开场，卖点是加绒不臃肿，11月15日发的。也可先识别截图，再在此核对或改写。" />
        <div class="example-row">
          <span class="muted example-label">示例</span>
          <button v-for="(example, index) in topicExamples" :key="index" class="example-chip"
                  @click="useTopicExample(example)">{{ example }}</button>
        </div>
        <div class="input-foot">
          <span class="hint">平台、品类、量级、场景、钩子会按词表校验，时间由系统换算。送给模型的文字不超过 1000 字；若截图原文更长，请看上方完整原文和截断说明。</span>
          <el-button type="primary" :loading="topicLoading" @click="parseTopic">
            <el-icon><MagicStick /></el-icon> 解析为草稿
          </el-button>
        </div>
      </div>

      <div class="card result-card">
        <template v-if="topicDraft">
          <div class="result-head">
            <div class="card-title">解析结果</div>
            <span class="pill" :class="topicDraft.source === 'MODEL' ? 'brand' : 'gray'">
              {{ topicDraft.source === 'MODEL' ? '本地模型 · ' + topicDraft.model : '规则解析' }}
            </span>
          </div>
          <div class="took">耗时 {{ topicDraft.tookMs }} ms · 确认无误后到登记页补充并提交</div>

          <div class="field-list">
            <div v-for="field in topicFields" :key="field.label" class="field-row">
              <span class="field-label">{{ field.label }}</span>
              <span v-if="field.value" class="field-value" :class="{ multiline: field.multiline }">{{ field.value }}</span>
              <span v-else class="field-empty">已留空，请在登记页确认</span>
            </div>
          </div>

          <div v-if="topicDraft.notes?.length" class="note-box">
            <div class="note-title">需要你确认</div>
            <ul>
              <li v-for="(note, index) in topicDraft.notes" :key="index">{{ note }}</li>
            </ul>
          </div>

          <div class="result-actions">
            <el-button @click="parseTopic">重新解析</el-button>
            <el-button type="primary" @click="goTopicForm">去登记页确认</el-button>
          </div>
        </template>

        <div v-else class="placeholder">
          <div class="placeholder-icon"><el-icon><EditPen /></el-icon></div>
          <div class="placeholder-title">左边写一段话，右边出草稿</div>
          <p>助手只负责把描述拆成字段，不会直接入库。标题、卖点等由你过目，词表外的值会被丢弃并提示。</p>
        </div>
      </div>
    </div>

    <div v-show="tab === 'retrieval'" class="agent-layout">
      <div class="card input-card">
        <div class="card-title" style="margin-bottom: 12px">说明想找什么参考</div>
        <el-input v-model="retrievalText" type="textarea" :rows="7" maxlength="1000" show-word-limit
                  placeholder="如：找同品类的针织衫通勤穿搭案例，场景是通勤，钩子是痛点开场" />
        <div class="example-row">
          <span class="muted example-label">示例</span>
          <button v-for="(example, index) in retrievalExamples" :key="index" class="example-chip"
                  @click="retrievalText = example">{{ example }}</button>
        </div>
        <div class="input-foot">
          <span class="hint">助手只生成条件，检索与排序仍按原有规则执行。</span>
          <el-button type="primary" :loading="retrievalLoading" @click="parseRetrieval">
            <el-icon><MagicStick /></el-icon> 解析条件
          </el-button>
        </div>
      </div>

      <div class="card result-card">
        <template v-if="retrievalDraft">
          <div class="result-head">
            <div class="card-title">解析结果</div>
            <span class="pill" :class="retrievalDraft.source === 'MODEL' ? 'brand' : 'gray'">
              {{ retrievalDraft.source === 'MODEL' ? '本地模型 · ' + retrievalDraft.model : '规则解析' }}
            </span>
          </div>
          <div class="took">耗时 {{ retrievalDraft.tookMs }} ms · 到调取页后可直接检索，也可继续改条件</div>

          <div class="field-list">
            <div v-for="field in retrievalFields" :key="field.label" class="field-row">
              <span class="field-label">{{ field.label }}</span>
              <span v-if="field.value" class="field-value" :class="{ multiline: field.multiline }">{{ field.value }}</span>
              <span v-else class="field-empty">未指定</span>
            </div>
          </div>

          <div v-if="retrievalDraft.notes?.length" class="note-box">
            <div class="note-title">需要你确认</div>
            <ul>
              <li v-for="(note, index) in retrievalDraft.notes" :key="index">{{ note }}</li>
            </ul>
          </div>

          <div class="result-actions">
            <el-button @click="parseRetrieval">重新解析</el-button>
            <el-button type="primary" @click="goRetrieval">按这些条件去调取</el-button>
          </div>
        </template>

        <div v-else class="placeholder">
          <div class="placeholder-icon"><el-icon><Aim /></el-icon></div>
          <div class="placeholder-title">一句话描述需求</div>
          <p>系统会把平台、品类、场景、钩子对齐到词表，并提炼卖点与关键词；识别不出的条件会明确标出。</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'

const router = useRouter()

const tab = ref('topic')
const status = ref({ enabled: true, reachable: false, model: '', message: '正在检查本地模型…' })

const topicText = ref('')
const topicLoading = ref(false)
const topicDraft = ref(null)
const fromOcr = ref(false)
const shotFile = ref(null)
const shotPreview = ref('')
const shotName = ref('')
const ocrLoading = ref(false)
const ocrResult = ref(null)

const retrievalText = ref('')
const retrievalLoading = ref(false)
const retrievalDraft = ref(null)

const topicExamples = [
  '给这款加绒卫衣登记选题，抖音，服装配饰，1万-10万粉，通勤场景，痛点开场，卖点是加绒不臃肿，11月15日发布',
  '小红书家居收纳选题，1万粉以下，出租屋改造场景，对比反差钩子，卖点是免打孔安装，11月18日发的'
]

const retrievalExamples = [
  '找同品类的针织衫通勤穿搭案例，场景通勤，钩子用痛点开场',
  '跨品类找灵感，收纳类内容，开箱场景，最好有前后对比'
]

const statusText = computed(() => {
  if (!status.value.enabled) return '智能解析已关闭'
  return status.value.reachable ? '本地模型在线' : '未连接模型 · 规则解析'
})

const statusClass = computed(() => {
  if (!status.value.enabled) return 'gray'
  return status.value.reachable ? 'brand' : 'amber'
})

const statusMessage = computed(() => {
  if (status.value.reachable && status.value.model) {
    return '本地模型在线（' + status.value.model + '）'
  }
  return status.value.message || ''
})

const topicFields = computed(() => {
  const draft = topicDraft.value
  if (!draft) return []
  const publish = draft.publishDate
    || (draft.publishDateText ? '未能换算：' + draft.publishDateText : null)
  return [
    { label: '选题标题', value: draft.title, multiline: true },
    { label: '核心卖点', value: draft.sellingPoint, multiline: true },
    { label: '平台', value: draft.platformLabel },
    { label: '品类', value: draft.categoryLabel },
    { label: '粉丝量级', value: draft.followerTierLabel },
    { label: '内容场景', value: draft.sceneLabel },
    { label: '钩子类型', value: draft.hookLabel },
    { label: '发布时间', value: publish }
  ]
})

const retrievalFields = computed(() => {
  const draft = retrievalDraft.value
  if (!draft) return []
  return [
    { label: '调取方式', value: draft.mode === 'SAME_CATEGORY' ? '同品类调取' : '跨品类找灵感' },
    { label: '平台', value: draft.platformLabel },
    { label: '品类', value: draft.categoryLabel },
    { label: '内容场景', value: draft.sceneLabel },
    { label: '钩子类型', value: draft.hookLabel },
    { label: '卖点描述', value: draft.sellingPoint, multiline: true },
    { label: '关键词', value: draft.keyword }
  ]
})

async function loadStatus() {
  try {
    status.value = await http.get('/agent/status')
  } catch (e) {
    status.value = { enabled: false, reachable: false, model: '', message: '状态检查失败' }
  }
}


function formatCandidate(value) {
  return value == null ? '未读到' : String(value)
}

function setShotFile(file) {
  if (!file) {
    return
  }
  const maxBytes = 6 * 1024 * 1024
  if (file.size > maxBytes) {
    ElMessage.warning('截图不能超过 6 MB')
    return
  }
  const name = file.name || 'clipboard-image.png'
  const extOk = /\.(png|jpe?g|webp|bmp)$/i.test(name) || (file.type && file.type.startsWith('image/'))
  if (!extOk) {
    ElMessage.warning('只接受 PNG、JPG、WEBP、BMP 截图')
    return
  }
  if (shotPreview.value) {
    URL.revokeObjectURL(shotPreview.value)
  }
  shotFile.value = file
  shotName.value = name
  shotPreview.value = URL.createObjectURL(file)
  ocrResult.value = null
}

function onShotChange(uploadFile) {
  if (uploadFile?.raw) {
    setShotFile(uploadFile.raw)
  }
}

function onPasteShot(event) {
  const items = event.clipboardData?.items || []
  for (const item of items) {
    if (item.type && item.type.startsWith('image/')) {
      const file = item.getAsFile()
      if (file) {
        event.preventDefault()
        const named = new File([file], file.name || 'pasted-image.png', { type: file.type || 'image/png' })
        setShotFile(named)
      }
      return
    }
  }
}

function clearShot() {
  if (shotPreview.value) {
    URL.revokeObjectURL(shotPreview.value)
  }
  shotFile.value = null
  shotPreview.value = ''
  shotName.value = ''
  ocrResult.value = null
  fromOcr.value = false
}

async function recognizeShot() {
  if (!shotFile.value) {
    ElMessage.warning('请先选择截图')
    return
  }
  ocrLoading.value = true
  try {
    const form = new FormData()
    form.append('file', shotFile.value, shotFile.value.name || 'screenshot.png')
    const result = await http.post('/agent/ocr-image', form, { timeout: 60000 })
    ocrResult.value = result
    topicText.value = result.usedText || ''
    fromOcr.value = true
    topicDraft.value = null
    if (!result.text) {
      ElMessage.warning('没有识别出文字，请换一张更清晰的截图，或直接在下方粘贴原文')
    } else if (result.truncated) {
      ElMessage.warning('识别原文超出 1000 字，已只把前 1000 字填入输入框，完整原文见上方，不会悄悄丢掉后半段')
    } else {
      ElMessage.success('已识别出文字，请核对后再解析为草稿')
    }
  } catch (e) {
    ocrResult.value = null
  } finally {
    ocrLoading.value = false
  }
}

function useTopicExample(example) {
  topicText.value = example
  fromOcr.value = false
}

async function parseTopic() {
  if (!topicText.value.trim()) {
    ElMessage.warning('先写一段描述')
    return
  }
  topicLoading.value = true
  try {
    topicDraft.value = await http.post('/agent/draft-topic', {
      text: topicText.value,
      fromOcr: fromOcr.value
    }, { timeout: 60000 })
  } catch (e) {
    topicDraft.value = null
  } finally {
    topicLoading.value = false
  }
}

async function parseRetrieval() {
  if (!retrievalText.value.trim()) {
    ElMessage.warning('先写一段描述')
    return
  }
  retrievalLoading.value = true
  try {
    retrievalDraft.value = await http.post('/agent/parse-retrieval', { text: retrievalText.value })
  } catch (e) {
    retrievalDraft.value = null
  } finally {
    retrievalLoading.value = false
  }
}

function goTopicForm() {
  sessionStorage.setItem('agent_topic_draft', JSON.stringify(topicDraft.value))
  router.push('/topics/new')
}

function goRetrieval() {
  sessionStorage.setItem('agent_retrieval_draft', JSON.stringify(retrievalDraft.value))
  router.push('/retrieval')
}

onMounted(loadStatus)
</script>

<style scoped>
.status-box { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; }
.status-note { font-size: 11.5px; color: var(--muted); }

.login-hint { margin-bottom: 16px; }
.login-hint :deep(.el-alert__title) { font-size: 13px; line-height: 1.7; font-weight: 400; }
.agent-tabs { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-bottom: 14px; max-width: 620px; }
.agent-tab { text-align: left; border: 1px solid var(--line); background: #fff; border-radius: 10px; padding: 12px 14px; cursor: pointer; display: flex; flex-direction: column; gap: 4px; transition: all .15s; }
.agent-tab strong { font-size: 13px; font-weight: 600; }
.agent-tab span { font-size: 11px; color: var(--muted); }
.agent-tab.active { border-color: var(--brand); background: rgba(15, 118, 110, 0.06); }
.agent-tab.active strong { color: var(--brand); }

.agent-layout { display: grid; grid-template-columns: 420px minmax(0, 1fr); gap: 16px; align-items: start; }
.input-card { padding: 20px 22px; position: sticky; top: 16px; }
.example-row { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 12px; }
.example-label { font-size: 11px; line-height: 22px; }
.example-chip { border: 1px dashed var(--line); background: #fbfdfb; border-radius: 99px; padding: 3px 10px; font-size: 11px; color: #566; cursor: pointer; max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.example-chip:hover { border-color: var(--brand); color: var(--brand); }

.upload-block { margin-bottom: 14px; }
.upload-label { font-size: 12px; color: var(--muted); margin-bottom: 8px; }
.shot-uploader :deep(.el-upload),
.shot-uploader :deep(.el-upload-dragger) { width: 100%; padding: 0; }
.shot-uploader :deep(.el-upload-dragger) { padding: 10px; min-height: 96px; display: flex; align-items: center; justify-content: center; }
.shot-placeholder { font-size: 12px; color: var(--muted); line-height: 1.7; padding: 12px; }
.shot-preview-wrap { width: 100%; text-align: center; }
.shot-preview { max-width: 100%; max-height: 220px; object-fit: contain; border-radius: 6px; display: block; margin: 0 auto; }
.shot-name { font-size: 11px; color: var(--muted); margin-top: 6px; word-break: break-all; }
.upload-actions { display: flex; gap: 8px; margin-top: 10px; }
.ocr-box { margin: 0 0 14px; background: #f7faf8; border: 1px solid var(--line); border-radius: 8px; padding: 10px 12px; }
.ocr-head { display: flex; justify-content: space-between; gap: 8px; font-size: 12px; font-weight: 600; margin-bottom: 6px; }
.ocr-warn { color: #8a6a1f; font-weight: 600; font-size: 11.5px; }
.ocr-text { margin: 0; max-height: 180px; overflow: auto; white-space: pre-wrap; word-break: break-word; font-size: 12px; line-height: 1.7; color: #2c3a35; }
.ocr-eng { margin-top: 8px; font-size: 12px; color: #8a6a1f; background: #fdf8ec; border: 1px solid #f0e2bf; border-radius: 6px; padding: 8px 10px; }
.ocr-eng-title { font-weight: 600; margin-bottom: 4px; }
.ocr-eng-row { display: flex; flex-wrap: wrap; gap: 12px; }
.ocr-eng p, .ocr-eng-note { margin: 6px 0 0; font-size: 11.5px; line-height: 1.7; color: #8a6a1f; }

.input-foot { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-top: 16px; }
.hint { font-size: 11.5px; color: var(--muted); line-height: 1.6; }

.result-card { padding: 20px 22px; min-height: 320px; }
.result-head { display: flex; justify-content: space-between; align-items: center; }
.took { font-size: 11.5px; color: var(--muted); margin: 6px 0 14px; }
.field-list { border-top: 1px solid var(--line); }
.field-row { display: flex; gap: 16px; padding: 10px 0; border-bottom: 1px solid var(--line); font-size: 12.5px; }
.field-label { width: 76px; flex: none; color: var(--muted); }
.field-value { flex: 1; min-width: 0; color: #2c3a35; line-height: 1.6; }
.field-value.multiline { white-space: pre-wrap; }
.field-empty { flex: 1; color: #b6bfba; }
.note-box { margin-top: 14px; background: #fdf8ec; border: 1px solid #f0e2bf; border-radius: 8px; padding: 12px 14px; }
.note-title { font-size: 12px; font-weight: 600; color: #8a6a1f; margin-bottom: 6px; }
.note-box ul { margin: 0; padding-left: 16px; font-size: 12px; line-height: 1.8; color: #8a6a1f; }
.result-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 18px; }

.placeholder { padding: 48px 24px; text-align: center; }
.placeholder-icon { font-size: 28px; color: var(--brand); margin-bottom: 12px; }
.placeholder-title { font-size: 14.5px; font-weight: 650; margin-bottom: 8px; }
.placeholder p { font-size: 12.5px; color: var(--muted); line-height: 1.9; max-width: 460px; margin: 0 auto; }

@media (max-width: 1100px) {
  .agent-layout { grid-template-columns: 1fr; }
  .input-card { position: static; }
}
</style>
