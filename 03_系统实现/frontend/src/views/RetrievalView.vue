<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">相近选题调取</h2>
        <p class="page-desc">基于场景、钩子、卖点与关键词的结构化召回，再用 TF-IDF 计算文本相似度排序，结果可解释、可复核。</p>
      </div>
      <div class="head-pills">
        <span v-if="fromAgent" class="pill brand">条件由智能助手解析</span>
        <span v-if="reference" class="pill brand">正在参考：{{ reference.code }}</span>
      </div>
    </div>

    <div class="retrieval-layout">
      <div class="card query-card">
        <div class="card-title" style="margin-bottom: 16px">调取条件</div>

        <div v-if="agentNotes.length" class="agent-note">
          <div v-for="(note, index) in agentNotes" :key="index">{{ note }}</div>
        </div>

        <div class="mode-switch">
          <button class="mode-btn" :class="{ active: form.mode === 'SAME_CATEGORY' }"
                  @click="form.mode = 'SAME_CATEGORY'">
            <strong>同品类调取</strong>
            <span>在相同品类内找可直接借鉴的案例</span>
          </button>
          <button class="mode-btn" :class="{ active: form.mode === 'NEW_CATEGORY' }"
                  @click="form.mode = 'NEW_CATEGORY'">
            <strong>跨品类找灵感</strong>
            <span>忽略品类，用相同场景与钩子找结构参考</span>
          </button>
        </div>

        <div class="grid-2">
          <el-form-item label="平台（选填）" label-position="top">
            <el-select v-model="form.platform" placeholder="不限平台" clearable style="width: 100%">
              <el-option v-for="o in dicts.PLATFORM" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item :label="form.mode === 'SAME_CATEGORY' ? '品类（必选）' : '品类（跨品类时忽略）'" label-position="top">
            <el-select v-model="form.category" placeholder="选择品类" :disabled="form.mode === 'NEW_CATEGORY'"
                       clearable style="width: 100%">
              <el-option v-for="o in dicts.CATEGORY" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="内容场景" label-position="top">
            <el-select v-model="form.scene" placeholder="选择场景" clearable style="width: 100%">
              <el-option v-for="o in dicts.SCENE" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="钩子类型" label-position="top">
            <el-select v-model="form.hook" placeholder="选择钩子" clearable style="width: 100%">
              <el-option v-for="o in dicts.HOOK" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item label="核心卖点 / 描述（选填）" label-position="top">
          <el-input v-model="form.sellingPoint" type="textarea" :rows="3"
                    placeholder="用自然语言描述要找的方向，如：针织开衫、亲肤、不起球、通勤叠穿" />
        </el-form-item>
        <el-form-item label="关键词（选填）" label-position="top">
          <el-input v-model="form.keyword" placeholder="如：通勤、收纳、低糖" clearable />
        </el-form-item>

        <div class="query-footer">
          <div class="limit-box">
            <span class="muted" style="font-size: 12px">返回条数</span>
            <el-radio-group v-model="form.limit" size="small">
              <el-radio-button :value="5">5</el-radio-button>
              <el-radio-button :value="10">10</el-radio-button>
              <el-radio-button :value="20">20</el-radio-button>
            </el-radio-group>
          </div>
          <el-button type="primary" :loading="searching" @click="search">
            <el-icon><Search /></el-icon> 开始调取
          </el-button>
        </div>
        <div class="hint">场景、钩子、卖点、关键词至少填写一项；条件越具体，召回越聚焦。</div>
      </div>

      <div class="result-col">
        <template v-if="result">
          <div class="result-summary">
            <span>召回 <strong>{{ result.candidateCount }}</strong> 条，展示 <strong>{{ result.resultCount }}</strong> 条</span>
            <span class="muted">耗时 {{ result.tookMs }} ms · {{ result.mode === 'SAME_CATEGORY' ? '同品类' : '跨品类' }}</span>
          </div>

          <div v-if="!result.items.length" class="card empty-state" style="padding: 48px 20px">
            {{ result.suggestion }}
          </div>

          <div v-for="item in result.items" :key="item.topicId" class="card result-card">
            <div class="rank-no">{{ item.rank }}</div>
            <div class="result-main">
              <div class="result-head">
                <div>
                  <div class="result-title" @click="openTopic(item)">{{ item.title }}</div>
                  <div class="result-meta">
                    <span class="mono">{{ item.code }}</span>
                    <span>{{ item.platformLabel }} · {{ item.categoryLabel }} · {{ item.followerTierLabel }}</span>
                    <span>{{ item.sceneLabel }} · {{ item.hookLabel }}</span>
                  </div>
                </div>
                <div class="result-side">
                  <span v-if="item.score?.state === 'RANKED'" class="pill brand">EI {{ item.score.ei }}</span>
                  <span v-else-if="item.score?.state === 'UNDETERMINED'" class="pill amber">未定级</span>
                  <span v-else class="pill gray">暂无指数</span>
                  <span class="sim-num">{{ (item.similarity * 100).toFixed(0) }}<small>%</small></span>
                </div>
              </div>

              <div class="sim-bar"><div class="sim-fill" :style="{ width: Math.max(6, item.similarity * 100) + '%' }"></div></div>

              <div class="reason-row">
                <span v-for="field in item.matchedFields" :key="field" class="match-chip">{{ fieldText(field) }}</span>
                <span class="reason-text">{{ item.reason }}</span>
              </div>

              <div class="selling">{{ item.sellingPoint }}</div>
            </div>
          </div>
        </template>

        <div v-else class="card placeholder">
          <div class="placeholder-icon"><el-icon><Connection /></el-icon></div>
          <div class="placeholder-title">填写条件，找可复用的结构</div>
          <p>
            系统先按场景、钩子、卖点关键词做字段召回，再对候选文本计算相似度。
            每条结果都会给出命中字段与相似度，便于判断是否值得借鉴。
          </p>
          <div class="placeholder-steps">
            <span>1. 选调取路径</span>
            <span>2. 填场景与卖点</span>
            <span>3. 按相似度与效果指数取舍</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'

const route = useRoute()
const router = useRouter()
const dicts = ref({})
const searching = ref(false)
const result = ref(null)
const reference = ref(null)
const fromAgent = ref(false)
const agentNotes = ref([])

const form = reactive({
  mode: 'SAME_CATEGORY', platform: '', category: '', scene: '', hook: '',
  sellingPoint: '', keyword: '', limit: 10
})

async function search() {
  if (form.mode === 'SAME_CATEGORY' && !form.category) {
    ElMessage.warning('同品类调取需要选择品类')
    return
  }
  if (!form.scene && !form.hook && !form.sellingPoint.trim() && !form.keyword.trim()) {
    ElMessage.warning('场景、钩子、卖点、关键词至少填写一项')
    return
  }
  searching.value = true
  try {
    const payload = {
      mode: form.mode,
      platform: form.platform || null,
      category: form.mode === 'SAME_CATEGORY' ? form.category : null,
      scene: form.scene || null,
      hook: form.hook || null,
      sellingPoint: form.sellingPoint || null,
      keyword: form.keyword || null,
      limit: form.limit
    }
    if (reference.value) payload.excludeTopicId = reference.value.id
    result.value = await http.post('/retrieval/search', payload)
  } finally {
    searching.value = false
  }
}

function openTopic(item) {
  router.push(`/topics/${item.topicId}`)
}

function fieldText(field) {
  return { scene: '场景相同', hook: '钩子相同', sellingPoint: '卖点重合', keyword: '关键词命中' }[field] || field
}

async function preloadReference(topicId) {
  const topic = await http.get(`/topics/${topicId}`)
  reference.value = topic
  Object.assign(form, {
    mode: 'SAME_CATEGORY',
    platform: topic.platform,
    category: topic.category,
    scene: topic.scene,
    hook: topic.hook,
    sellingPoint: topic.sellingPoint,
    keyword: ''
  })
  await search()
}

onMounted(async () => {
  dicts.value = await http.get('/dicts')
  if (applyAgentDraft()) {
    await search()
  } else if (route.query.topicId) {
    await preloadReference(route.query.topicId)
  }
})

function applyAgentDraft() {
  const raw = sessionStorage.getItem('agent_retrieval_draft')
  if (!raw) {
    return false
  }
  sessionStorage.removeItem('agent_retrieval_draft')
  try {
    const draft = JSON.parse(raw)
    Object.assign(form, {
      mode: draft.mode || 'SAME_CATEGORY',
      platform: draft.platform || '',
      category: draft.category || '',
      scene: draft.scene || '',
      hook: draft.hook || '',
      sellingPoint: draft.sellingPoint || '',
      keyword: draft.keyword || '',
      limit: form.limit
    })
    agentNotes.value = draft.notes || []
    fromAgent.value = true
    return true
  } catch (e) {
    return false
  }
}
</script>

<style scoped>
.retrieval-layout { display: grid; grid-template-columns: 380px minmax(0, 1fr); gap: 16px; align-items: start; }
.head-pills { display: flex; gap: 8px; flex-wrap: wrap; }
.agent-note { background: #fdf8ec; border: 1px solid #f0e2bf; border-radius: 8px; padding: 10px 12px; font-size: 11.5px; color: #8a6a1f; line-height: 1.7; margin-bottom: 14px; }
.query-card { padding: 20px 22px; position: sticky; top: 16px; }
.mode-switch { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin-bottom: 16px; }
.mode-btn { text-align: left; border: 1px solid var(--line); background: #fff; border-radius: 8px; padding: 10px 12px; cursor: pointer; display: flex; flex-direction: column; gap: 4px; transition: all .15s; }
.mode-btn strong { font-size: 12.5px; font-weight: 600; }
.mode-btn span { font-size: 10.5px; color: var(--muted); line-height: 1.5; }
.mode-btn.active { border-color: var(--brand); background: rgba(15, 118, 110, 0.06); }
.mode-btn.active strong { color: var(--brand); }
.grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 0 12px; }
.query-footer { display: flex; justify-content: space-between; align-items: center; margin-top: 8px; }
.limit-box { display: flex; align-items: center; gap: 8px; }
.hint { margin-top: 14px; font-size: 11.5px; color: var(--muted); line-height: 1.7; }
.result-col { display: flex; flex-direction: column; gap: 12px; }
.result-summary { display: flex; justify-content: space-between; font-size: 12.5px; padding: 0 4px; }
.result-card { display: flex; gap: 16px; padding: 18px 20px; }
.rank-no { width: 30px; height: 30px; border-radius: 8px; background: var(--ink); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 13px; font-weight: 600; flex-shrink: 0; }
.result-main { flex: 1; min-width: 0; }
.result-head { display: flex; justify-content: space-between; gap: 18px; }
.result-title { font-size: 14.5px; font-weight: 600; cursor: pointer; line-height: 1.45; }
.result-title:hover { color: var(--brand); }
.result-meta { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 6px; font-size: 11px; color: var(--muted); }
.result-side { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; flex-shrink: 0; }
.sim-num { font-size: 20px; font-weight: 650; color: var(--brand); letter-spacing: -0.02em; }
.sim-num small { font-size: 10px; font-weight: 500; color: var(--muted); margin-left: 1px; }
.sim-bar { height: 3px; background: #eef2ef; border-radius: 99px; margin: 12px 0 10px; overflow: hidden; }
.sim-fill { height: 100%; background: linear-gradient(90deg, #7fc4b9, var(--brand)); border-radius: 99px; }
.reason-row { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.match-chip { font-size: 10.5px; padding: 2px 8px; border-radius: 99px; background: rgba(15, 118, 110, 0.09); color: var(--brand); }
.reason-text { font-size: 11.5px; color: var(--muted); line-height: 1.6; }
.selling { margin-top: 10px; font-size: 12.5px; color: #445; line-height: 1.7; border-left: 2px solid var(--line); padding-left: 10px; }
.placeholder { padding: 56px 30px; text-align: center; }
.placeholder-icon { font-size: 30px; color: var(--brand); margin-bottom: 14px; }
.placeholder-title { font-size: 15px; font-weight: 650; margin-bottom: 10px; }
.placeholder p { font-size: 12.5px; color: var(--muted); line-height: 1.9; max-width: 520px; margin: 0 auto; }
.placeholder-steps { display: flex; justify-content: center; gap: 18px; margin-top: 22px; font-size: 11.5px; color: var(--muted); flex-wrap: wrap; }
.placeholder-steps span { background: #f4f7f4; padding: 5px 12px; border-radius: 99px; }
@media (max-width: 1100px) {
  .retrieval-layout { grid-template-columns: 1fr; }
  .query-card { position: static; }
}
</style>
