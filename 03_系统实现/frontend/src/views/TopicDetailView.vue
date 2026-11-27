<template>
  <div class="page" v-loading="loading">
    <template v-if="topic">
      <div class="page-head detail-head">
        <div>
          <div class="crumb">
            <el-link :underline="false" @click="$router.push('/topics')">选题库</el-link>
            <span>/</span>
            <span class="mono">{{ topic.code }}</span>
            <span class="pill" :class="topic.source === 'SAMPLE' ? 'gray' : 'brand'">
              {{ topic.source === 'SAMPLE' ? '公开样本' : '自建选题' }}
            </span>
            <span class="pill" :class="topic.status === 'ACTIVE' ? '' : 'gray'">
              {{ topic.status === 'ACTIVE' ? '正常' : '已归档' }}
            </span>
          </div>
          <h2 class="page-title detail-title">{{ topic.title }}</h2>
          <p class="page-desc">
            {{ topic.platformLabel }} · {{ topic.categoryLabel }} · {{ topic.followerTierLabel }} ·
            {{ topic.sceneLabel }} · {{ topic.hookLabel }} · 发布于 {{ topic.publishDate }}
          </p>
        </div>
        <div class="head-actions">
          <el-button @click="$router.push({ path: '/retrieval', query: { topicId: topic.id } })">
            <el-icon><Connection /></el-icon> 找相近案例
          </el-button>
          <el-button v-if="canWrite" @click="$router.push(`/topics/${topic.id}/edit`)">
            <el-icon><EditPen /></el-icon> 修改
          </el-button>
          <el-button v-if="canWrite && topic.status === 'ACTIVE'" plain type="danger" @click="archive">归档</el-button>
        </div>
      </div>

      <div class="detail-grid">
        <div class="main-col">
          <div class="card">
            <div class="card-head">
              <div class="card-title">选题信息</div>
            </div>
            <div class="info-grid">
              <div class="info-item">
                <span class="info-label">核心卖点</span>
                <span class="info-value">{{ topic.sellingPoint }}</span>
              </div>
              <div class="info-item">
                <span class="info-label">拍摄安排</span>
                <span class="info-value">{{ topic.shootPlan || '未填写' }}</span>
              </div>
              <div class="info-item">
                <span class="info-label">备注</span>
                <span class="info-value">{{ topic.memo || '—' }}</span>
              </div>
              <div class="info-item">
                <span class="info-label">登记时间</span>
                <span class="info-value">{{ topic.createdAt?.replace('T', ' ') || '—' }}</span>
              </div>
            </div>
          </div>

          <div class="card score-card">
            <div class="card-head">
              <div class="card-title">效果指数</div>
              <span class="muted" style="font-size: 11.5px">方案 A · 第 7 天互动量百分位</span>
            </div>
            <div v-if="score && score.state === 'RANKED'" class="score-hero">
              <div class="score-big">
                <span class="score-value">{{ score.ei }}</span>
                <span class="score-unit">/ 100</span>
              </div>
              <div class="score-detail">
                <div class="score-row">
                  <span>互动总量 E</span><strong>{{ score.rawE }}</strong>
                </div>
                <div class="score-row">
                  <span>组内位置</span><strong>第 {{ score.rankR }} 名</strong>
                </div>
                <div class="score-row">
                  <span>对照分组</span><strong>{{ score.groupDesc }}</strong>
                </div>
                <div class="score-row">
                  <span>同组样本</span><strong>{{ score.groupN }} 条</strong>
                </div>
                <div class="score-formula">
                  EI = round((r − 1) / (n − 1) × 100)，r 为升序平均名次，n 为同组已完整回流条数
                </div>
              </div>
            </div>
            <div v-else-if="score" class="score-undetermined">
              <div class="pill amber">未定级</div>
              <p>{{ score.reason }}</p>
              <p class="muted">
                分组：{{ score.groupDesc }}，同组已完整回流 {{ score.groupN }} 条。
                样本不足时不强行给分，避免误导投放判断。
              </p>
            </div>
            <div v-else class="score-undetermined">
              <div class="pill gray">暂无指数</div>
              <p>{{ engagementHint }}</p>
            </div>
          </div>

          <div class="card">
            <div class="card-head">
              <div class="card-title">相近案例</div>
              <el-link type="primary" :underline="false" @click="$router.push({ path: '/retrieval', query: { topicId: topic.id } })">
                查看完整调取
              </el-link>
            </div>
            <div v-if="similar.length" class="similar-list">
              <div v-for="item in similar" :key="item.topicId" class="similar-item" @click="openSimilar(item)">
                <div class="similar-main">
                  <div class="similar-title">{{ item.title }}</div>
                  <div class="similar-meta">
                    <span class="mono">{{ item.code }}</span>
                    <span>{{ item.platformLabel }} · {{ item.categoryLabel }} · {{ item.followerTierLabel }}</span>
                  </div>
                </div>
                <div class="similar-side">
                  <span v-if="item.score?.state === 'RANKED'" class="pill brand">EI {{ item.score.ei }}</span>
                  <span v-else class="pill gray">未定级</span>
                  <span class="muted" style="font-size: 11px">相似度 {{ (item.similarity * 100).toFixed(0) }}%</span>
                </div>
              </div>
            </div>
            <div v-else class="empty-state" style="padding: 24px 0">
              暂无相近案例。可能是同分组样本还少，或该选题字段组合较独特。
            </div>
          </div>
        </div>

        <div class="side-col">
          <div class="card">
            <div class="card-head">
              <div class="card-title">第 7 天回流</div>
              <span class="pill" :class="engagementClass(topic.engagementState)">
                {{ engagementText(topic.engagementState) }}
              </span>
            </div>
            <template v-if="topic.engagement">
              <div class="eng-row"><span>采集日期</span><strong>{{ topic.engagement.collectedOn }}</strong></div>
              <div class="eng-row"><span>点赞</span><strong>{{ showNum(topic.engagement.likes) }}</strong></div>
              <div class="eng-row"><span>收藏</span><strong>{{ showNum(topic.engagement.collects) }}</strong></div>
              <div class="eng-row"><span>评论</span><strong>{{ showNum(topic.engagement.comments) }}</strong></div>
              <div v-if="topic.engagement.missingFields?.length" class="missing-note">
                缺失：{{ topic.engagement.missingFields.map(fieldText).join('、') }}
              </div>
            </template>
            <div v-else class="eng-empty">
              {{ pendingHint }}
            </div>
            <el-button v-if="canRegister" type="primary" class="eng-btn" @click="openDialog">
              {{ topic.engagement ? '更新回流数据' : '登记回流数据' }}
            </el-button>
            <p v-if="!canRegister" class="muted reg-note">公开样本只读，如需维护请联系管理员。</p>
          </div>

          <div class="card note-card">
            <div class="tip-title">指数口径提醒</div>
            <p>
              只有点赞、收藏、评论三项齐全，才会进入当期计算。缺失任何一项都记为「部分缺失」，
              不参与排名，也不会显示历史分数。
            </p>
          </div>
        </div>
      </div>
    </template>

    <el-dialog v-model="dialogVisible" title="登记第 7 天互动数据" width="480px" :close-on-click-modal="false">
      <el-form ref="engFormRef" :model="engForm" :rules="engRules" label-width="82px">
        <el-form-item label="采集日期">
          <el-date-picker v-model="engForm.collectedOn" type="date" value-format="YYYY-MM-DD"
                          placeholder="默认为今天" style="width: 100%" />
        </el-form-item>
        <el-form-item label="整条不可见">
          <el-switch v-model="engForm.unavailable" />
          <span class="muted" style="margin-left: 10px; font-size: 12px">已删除或无法查看时打开</span>
        </el-form-item>
        <template v-if="!engForm.unavailable">
          <el-form-item label="点赞">
            <el-input-number v-model="engForm.likes" :min="0" :controls="false" placeholder="可留空" style="width: 100%" />
          </el-form-item>
          <el-form-item label="收藏">
            <el-input-number v-model="engForm.collects" :min="0" :controls="false" placeholder="可留空" style="width: 100%" />
          </el-form-item>
          <el-form-item label="评论">
            <el-input-number v-model="engForm.comments" :min="0" :controls="false" placeholder="可留空" style="width: 100%" />
          </el-form-item>
          <div class="dialog-tip">三项齐全则立即重算指数；只填部分会保存为「部分缺失」，不进入评分。</div>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEngagement">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api/http'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const topic = ref(null)
const similar = ref([])
const dialogVisible = ref(false)
const engFormRef = ref()
const engForm = reactive({ collectedOn: '', likes: null, collects: null, comments: null, unavailable: false })

const score = computed(() => topic.value?.latestScore || null)

const canWrite = computed(() => {
  if (!topic.value) return false
  if (auth.isAdmin) return true
  return topic.value.source === 'SELF' && topic.value.mine
})

const canRegister = computed(() => {
  if (!topic.value) return false
  if (topic.value.status !== 'ACTIVE') return false
  return auth.isAdmin || (topic.value.source === 'SELF' && topic.value.mine)
})

const pendingHint = computed(() => {
  if (!topic.value) return ''
  if (topic.value.status !== 'ACTIVE') return '选题已归档，不再要求回流。'
  const today = new Date()
  const publish = new Date(`${topic.value.publishDate}T00:00:00`)
  const diff = Math.floor((today - publish) / 86400000)
  if (diff < 7) return `发布满 7 天后才登记，还剩 ${7 - diff} 天。`
  return '已到回流时间，请登记点赞、收藏、评论。'
})

const engagementHint = computed(() => {
  if (!topic.value?.engagement) return '尚未登记第 7 天互动数据，暂不计算指数。'
  if (topic.value.engagement.state === 'PARTIAL') return '互动数据不完整，补齐三项后才会进入评分。'
  if (topic.value.engagement.state === 'UNAVAILABLE') return '该条内容不可见，不参与评分。'
  return '已回流完整，等待下一批计算。'
})

const engRules = {
  collectedOn: [{ required: true, message: '请选择采集日期', trigger: 'change' }]
}

async function load() {
  loading.value = true
  try {
    topic.value = await http.get(`/topics/${route.params.id}`)
    try {
      const res = await http.get(`/topics/${route.params.id}/similar`, { params: { limit: 4 } })
      similar.value = res.items || []
    } catch {
      similar.value = []
    }
  } finally {
    loading.value = false
  }
}

function openSimilar(item) {
  router.push(`/topics/${item.topicId}`)
}

function openDialog() {
  const eng = topic.value.engagement
  Object.assign(engForm, {
    collectedOn: eng?.collectedOn || new Date().toISOString().slice(0, 10),
    likes: eng?.likes ?? null,
    collects: eng?.collects ?? null,
    comments: eng?.comments ?? null,
    unavailable: topic.value.engagementState === 'UNAVAILABLE'
  })
  dialogVisible.value = true
}

async function saveEngagement() {
  if (!engForm.unavailable && engForm.likes == null && engForm.collects == null && engForm.comments == null) {
    ElMessage.warning('至少填写一项互动数据，或打开「整条不可见」')
    return
  }
  saving.value = true
  try {
    const payload = {
      dayOffset: 7,
      collectedOn: engForm.collectedOn,
      likes: engForm.unavailable ? null : engForm.likes,
      collects: engForm.unavailable ? null : engForm.collects,
      comments: engForm.unavailable ? null : engForm.comments,
      unavailable: engForm.unavailable
    }
    const res = await http.put(`/topics/${route.params.id}/engagement`, payload)
    dialogVisible.value = false
    if (res.reason) {
      ElMessage.info(res.reason)
    } else {
      ElMessage.success('已保存并重算指数')
    }
    await load()
  } finally {
    saving.value = false
  }
}

async function archive() {
  await ElMessageBox.confirm('归档后不再出现在调取结果与待回流列表中，历史数据会保留。确认归档？', '归档选题', {
    confirmButtonText: '确认归档', cancelButtonText: '取消', type: 'warning'
  })
  await http.post(`/topics/${topic.value.id}/archive`)
  ElMessage.success('已归档')
  load()
}

function engagementText(state) {
  return { COMPLETE: '已完整回流', PARTIAL: '部分缺失', UNAVAILABLE: '不可见' }[state] || '未登记'
}
function engagementClass(state) {
  return { COMPLETE: 'brand', PARTIAL: 'amber', UNAVAILABLE: 'danger' }[state] || 'gray'
}
function showNum(value) {
  return value == null ? '—' : value.toLocaleString()
}
function fieldText(field) {
  return { likes: '点赞', collects: '收藏', comments: '评论' }[field] || field
}

onMounted(load)
</script>

<style scoped>
.detail-head { align-items: flex-start; }
.crumb { display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--muted); margin-bottom: 8px; }
.detail-title { font-size: 24px; line-height: 1.35; margin-bottom: 8px; }
.head-actions { display: flex; gap: 8px; flex-wrap: wrap; justify-content: flex-end; }
.detail-grid { display: grid; grid-template-columns: minmax(0, 1fr) 316px; gap: 16px; align-items: start; }
.main-col, .side-col { display: flex; flex-direction: column; gap: 16px; }
.card-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; }
.card-title { font-size: 14px; font-weight: 650; }
.info-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px 24px; }
.info-item { display: flex; flex-direction: column; gap: 6px; }
.info-label { font-size: 11.5px; color: var(--muted); }
.info-value { font-size: 13px; line-height: 1.7; }
.score-card { background: linear-gradient(150deg, #ffffff 20%, #f2f9f6 100%); }
.score-hero { display: flex; gap: 34px; align-items: center; }
.score-big { display: flex; align-items: baseline; gap: 4px; }
.score-value { font-size: 64px; font-weight: 700; letter-spacing: -0.04em; color: var(--brand); line-height: 1; }
.score-unit { font-size: 14px; color: var(--muted); }
.score-detail { flex: 1; display: flex; flex-direction: column; gap: 7px; }
.score-row { display: flex; justify-content: space-between; font-size: 12.5px; color: var(--muted); max-width: 330px; }
.score-row strong { color: var(--ink); font-weight: 600; }
.score-formula { margin-top: 8px; font-size: 11px; color: var(--muted); background: rgba(15, 118, 110, 0.06); padding: 8px 10px; border-radius: 6px; }
.score-undetermined { display: flex; flex-direction: column; gap: 8px; }
.score-undetermined p { margin: 0; font-size: 13px; line-height: 1.75; }
.similar-list { display: flex; flex-direction: column; }
.similar-item { display: flex; justify-content: space-between; gap: 16px; padding: 12px 2px; border-bottom: 1px solid var(--line); cursor: pointer; }
.similar-item:last-child { border-bottom: none; }
.similar-item:hover .similar-title { color: var(--brand); }
.similar-title { font-size: 13px; font-weight: 550; margin-bottom: 5px; }
.similar-meta { display: flex; gap: 10px; font-size: 11px; color: var(--muted); flex-wrap: wrap; }
.similar-side { display: flex; flex-direction: column; align-items: flex-end; gap: 5px; flex-shrink: 0; }
.eng-row { display: flex; justify-content: space-between; padding: 8px 0; font-size: 13px; border-bottom: 1px dashed var(--line); }
.eng-row:last-of-type { border-bottom: none; }
.eng-row span { color: var(--muted); }
.eng-empty { font-size: 12.5px; line-height: 1.8; color: var(--muted); padding: 6px 0 12px; }
.missing-note { margin-top: 10px; font-size: 12px; color: #b45309; background: #fef7e6; padding: 8px 10px; border-radius: 6px; }
.eng-btn { width: 100%; margin-top: 12px; }
.reg-note { font-size: 12px; line-height: 1.7; margin: 10px 0 0; }
.note-card { background: #fbfdfa; }
.tip-title { font-size: 12.5px; font-weight: 650; margin-bottom: 8px; }
.note-card p { margin: 0; font-size: 12px; line-height: 1.8; color: var(--muted); }
.dialog-tip { font-size: 12px; color: var(--muted); line-height: 1.7; margin-top: -4px; }
@media (max-width: 1100px) {
  .detail-grid { grid-template-columns: 1fr; }
  .info-grid { grid-template-columns: 1fr; }
  .score-hero { flex-direction: column; align-items: flex-start; gap: 18px; }
}
</style>
