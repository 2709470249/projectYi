<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <h2 class="page-title">{{ isEdit ? '修改选题' : '登记选题' }}</h2>
        <p class="page-desc">
          {{ isEdit ? '修改只影响登记信息，已回流的效果数据与历史指数不会被改写。' : '登记后进入选题库，发布满 7 天后可在「待回流」登记互动数据。' }}
        </p>
      </div>
      <el-button @click="$router.back()">
        <el-icon><Back /></el-icon> 返回
      </el-button>
    </div>

    <div v-if="draftApplied" class="card draft-banner">
      <div class="draft-title">
        <el-icon><MagicStick /></el-icon>
        已按智能助手草稿填入，请逐项核对后再提交
      </div>
      <div v-if="!draftNotes.length" class="draft-text">
        标题与卖点取自你的原话，可直接修改；词表类字段已按当前启用选项对齐。
      </div>
      <ul v-else>
        <li v-for="(note, index) in draftNotes" :key="index">{{ note }}</li>
      </ul>
    </div>

    <div class="form-layout">
      <div class="card form-card">
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large">
          <div class="section-title">内容信息</div>
          <el-form-item label="选题标题" prop="title">
            <el-input v-model="form.title" maxlength="120" show-word-limit
                      placeholder="如：秋季针织开衫三套通勤搭配，突出不臃肿" />
          </el-form-item>

          <el-form-item label="核心卖点" prop="sellingPoint">
            <el-input v-model="form.sellingPoint" type="textarea" :rows="3" maxlength="200" show-word-limit
                      placeholder="写清商品差异点，调取相近案例时会参与匹配" />
          </el-form-item>

          <div class="grid-3">
            <el-form-item label="平台" prop="platform">
              <el-select v-model="form.platform" placeholder="选择平台" style="width: 100%">
                <el-option v-for="o in dicts.PLATFORM" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="品类" prop="category">
              <el-select v-model="form.category" placeholder="选择品类" style="width: 100%">
                <el-option v-for="o in dicts.CATEGORY" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="粉丝量级" prop="followerTier">
              <el-select v-model="form.followerTier" placeholder="选择量级" style="width: 100%">
                <el-option v-for="o in dicts.FOLLOWER_TIER" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </div>

          <div class="grid-3">
            <el-form-item label="内容场景" prop="scene">
              <el-select v-model="form.scene" placeholder="选择场景" style="width: 100%">
                <el-option v-for="o in dicts.SCENE" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="钩子类型" prop="hook">
              <el-select v-model="form.hook" placeholder="选择钩子" style="width: 100%">
                <el-option v-for="o in dicts.HOOK" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="发布时间" prop="publishDate">
              <el-date-picker v-model="form.publishDate" type="date" value-format="YYYY-MM-DD"
                              placeholder="选择日期" :disabled-date="disableFuture" style="width: 100%" />
            </el-form-item>
          </div>

          <div class="section-title" style="margin-top: 8px">执行信息（选填）</div>
          <el-form-item label="拍摄安排">
            <el-input v-model="form.shootPlan" maxlength="200" show-word-limit
                      placeholder="如：周末室内自然光拍摄，3 套搭配各 6 个镜头" />
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="form.memo" type="textarea" :rows="2" maxlength="500" show-word-limit
                      placeholder="内部备注，导出时不会包含敏感账号信息" />
          </el-form-item>

          <div class="form-actions">
            <el-button size="large" @click="$router.back()">取消</el-button>
            <el-button type="primary" size="large" :loading="saving" @click="submit">
              {{ isEdit ? '保存修改' : '登记入库' }}
            </el-button>
          </div>
        </el-form>
      </div>

      <div class="side">
        <div class="card tip-card">
          <div class="tip-title">登记口径</div>
          <ul class="tip-list">
            <li>平台、品类、粉丝量级三项决定效果指数的对照分组，请如实选择。</li>
            <li>发布时间决定回流时间点：发布后第 7 天的数据才纳入计算。</li>
            <li>核心卖点会与场景、钩子一起参与相近案例匹配。</li>
            <li>同一账号的公开样本收录有数量上限，由管理员在样本库维护。</li>
          </ul>
        </div>
        <div class="card tip-card soft">
          <div class="tip-title">效果指数怎么来</div>
          <p class="tip-text">
            先按「平台 × 品类 × 粉丝量级」分组，把发布后第 7 天的点赞、收藏、评论相加得到互动总量 E，
            组内按 E 排序后换算成 0–100 的百分位分数。样本不足时标记为「未定级」，不会硬算。
          </p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'

const route = useRoute()
const router = useRouter()
const formRef = ref()
const loading = ref(false)
const saving = ref(false)
const dicts = ref({})
const draftNotes = ref([])
const draftApplied = ref(false)
const isEdit = computed(() => Boolean(route.params.id))

const form = reactive({
  title: '', platform: '', category: '', followerTier: '', scene: '', hook: '',
  sellingPoint: '', publishDate: '', shootPlan: '', memo: ''
})

const rules = {
  title: [{ required: true, message: '请填写标题', trigger: 'blur' }],
  platform: [{ required: true, message: '请选择平台', trigger: 'change' }],
  category: [{ required: true, message: '请选择品类', trigger: 'change' }],
  followerTier: [{ required: true, message: '请选择粉丝量级', trigger: 'change' }],
  scene: [{ required: true, message: '请选择内容场景', trigger: 'change' }],
  hook: [{ required: true, message: '请选择钩子类型', trigger: 'change' }],
  sellingPoint: [{ required: true, message: '请填写核心卖点', trigger: 'blur' }],
  publishDate: [{ required: true, message: '请选择发布时间', trigger: 'change' }]
}

function disableFuture(date) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return date.getTime() > today.getTime()
}

async function submit() {
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = { ...form }
    if (!payload.shootPlan) payload.shootPlan = null
    if (!payload.memo) payload.memo = null
    if (isEdit.value) {
      await http.put(`/topics/${route.params.id}`, payload)
      ElMessage.success('已保存修改')
      router.push(`/topics/${route.params.id}`)
    } else {
      const data = await http.post('/topics', payload)
      ElMessage.success('已登记入库')
      router.push(`/topics/${data.id}`)
    }
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  dicts.value = await http.get('/dicts')
  if (isEdit.value) {
    loading.value = true
    try {
      const topic = await http.get(`/topics/${route.params.id}`)
      Object.assign(form, {
        title: topic.title,
        platform: topic.platform,
        category: topic.category,
        followerTier: topic.followerTier,
        scene: topic.scene,
        hook: topic.hook,
        sellingPoint: topic.sellingPoint,
        publishDate: topic.publishDate,
        shootPlan: topic.shootPlan || '',
        memo: topic.memo || ''
      })
    } finally {
      loading.value = false
    }
  } else {
    applyAgentDraft()
  }
})

function applyAgentDraft() {
  const raw = sessionStorage.getItem('agent_topic_draft')
  if (!raw) {
    return
  }
  sessionStorage.removeItem('agent_topic_draft')
  try {
    const draft = JSON.parse(raw)
    Object.assign(form, {
      title: draft.title || '',
      sellingPoint: draft.sellingPoint || '',
      platform: draft.platform || '',
      category: draft.category || '',
      followerTier: draft.followerTier || '',
      scene: draft.scene || '',
      hook: draft.hook || '',
      publishDate: draft.publishDate || ''
    })
    draftNotes.value = draft.notes || []
    draftApplied.value = true
  } catch (e) {
    draftNotes.value = []
    draftApplied.value = false
  }
}
</script>

<style scoped>
.form-layout { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 16px; align-items: start; }
.draft-banner { padding: 14px 18px; margin-bottom: 14px; background: #fdf8ec; border: 1px solid #f0e2bf; }
.draft-title { display: flex; align-items: center; gap: 6px; font-size: 12.5px; font-weight: 600; color: #8a6a1f; }
.draft-banner ul { margin: 6px 0 0; padding-left: 20px; font-size: 12px; line-height: 1.8; color: #8a6a1f; }
.draft-text { margin-top: 6px; font-size: 12px; line-height: 1.8; color: #8a6a1f; }
.form-card { padding: 26px 28px 22px; }
.section-title { font-size: 12px; font-weight: 650; letter-spacing: 0.08em; color: var(--muted); margin-bottom: 14px; text-transform: uppercase; }
.grid-3 { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
.form-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 10px; padding-top: 18px; border-top: 1px solid var(--line); }
.side { display: flex; flex-direction: column; gap: 14px; }
.tip-card { padding: 18px 20px; }
.tip-card.soft { background: linear-gradient(160deg, #f0f7f4, #fbfdfa); }
.tip-title { font-size: 13px; font-weight: 650; margin-bottom: 10px; }
.tip-list { margin: 0; padding-left: 16px; font-size: 12.5px; line-height: 1.85; color: var(--muted); }
.tip-text { margin: 0; font-size: 12.5px; line-height: 1.8; color: var(--muted); }
@media (max-width: 1100px) {
  .form-layout { grid-template-columns: 1fr; }
  .grid-3 { grid-template-columns: 1fr; }
}
</style>
