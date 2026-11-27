<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">公开样本库</h2>
        <p class="page-desc">公开样本供所有商家做相近案例调取。账号编号为内部字段，只用于去重与数量控制，不展示给商家、不参与导出。</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button @click="downloadTemplate">
          <el-icon><Download /></el-icon> 下载模板
        </el-button>
        <el-button @click="importVisible = true">
          <el-icon><Upload /></el-icon> 批量导入
        </el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon> 录入样本
        </el-button>
      </div>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="搜索标题或卖点" clearable style="width: 230px" @keyup.enter="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="query.platform" placeholder="平台" clearable style="width: 120px">
          <el-option v-for="o in dicts.PLATFORM" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-select v-model="query.category" placeholder="品类" clearable style="width: 140px">
          <el-option v-for="o in dicts.CATEGORY" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-button type="primary" plain @click="search">筛选</el-button>
        <el-button text @click="reset">重置</el-button>
        <div class="spacer"></div>
        <span class="muted" style="font-size: 12px">共 {{ total }} 条样本</span>
      </div>

      <el-table :data="rows" v-loading="loading" style="width: 100%">
        <el-table-column label="样本" min-width="300">
          <template #default="{ row }">
            <div class="topic-title" @click="$router.push(`/topics/${row.id}`)">{{ row.title }}</div>
            <div class="topic-meta">
              <span class="mono">{{ row.code }}</span>
              <span>{{ row.sceneLabel }} · {{ row.hookLabel }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="平台 / 品类" width="150">
          <template #default="{ row }">
            <div>{{ row.platformLabel }}</div>
            <div class="muted" style="font-size: 11px">{{ row.categoryLabel }} · {{ row.followerTierLabel }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="publishDate" label="发布时间" width="112" />
        <el-table-column label="回流" width="100">
          <template #default="{ row }">
            <span class="pill" :class="row.engagementState === 'COMPLETE' ? 'brand' : row.engagementState === 'PARTIAL' ? 'amber' : 'gray'">
              {{ engagementText(row.engagementState) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="效果指数" width="96" align="right">
          <template #default="{ row }">
            <strong v-if="row.latestScore?.state === 'RANKED'" style="color: var(--brand)">{{ row.latestScore.ei }}</strong>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" align="right">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openEdit(row)">编辑</el-link>
            <el-link type="primary" :underline="false" style="margin-left: 12px"
                     @click="$router.push(`/topics/${row.id}`)">详情</el-link>
          </template>
        </el-table-column>
        <template #empty><div class="empty-state">没有匹配的样本</div></template>
      </el-table>

      <div class="pager">
        <span class="muted">共 {{ total }} 条</span>
        <el-pagination v-model:current-page="query.page" layout="prev, pager, next" :page-size="20" :total="total"
                       @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑样本' : '录入样本'" width="640px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="120" show-word-limit />
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="平台" prop="platform">
            <el-select v-model="form.platform" style="width: 100%">
              <el-option v-for="o in dicts.PLATFORM" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="品类" prop="category">
            <el-select v-model="form.category" style="width: 100%">
              <el-option v-for="o in dicts.CATEGORY" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="粉丝量级" prop="followerTier">
            <el-select v-model="form.followerTier" style="width: 100%">
              <el-option v-for="o in dicts.FOLLOWER_TIER" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="发布时间" prop="publishDate">
            <el-date-picker v-model="form.publishDate" type="date" value-format="YYYY-MM-DD"
                            :disabled-date="disableFuture" style="width: 100%" />
          </el-form-item>
          <el-form-item label="内容场景" prop="scene">
            <el-select v-model="form.scene" style="width: 100%">
              <el-option v-for="o in dicts.SCENE" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="钩子类型" prop="hook">
            <el-select v-model="form.hook" style="width: 100%">
              <el-option v-for="o in dicts.HOOK" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="账号编号">
            <el-input v-model="form.accountRef" placeholder="内部去重字段，不对外展示" maxlength="64" />
          </el-form-item>
          <el-form-item label="采集日期">
            <el-date-picker v-model="form.collectDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <el-form-item label="核心卖点" prop="sellingPoint">
          <el-input v-model="form.sellingPoint" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importVisible" title="批量导入样本" width="560px" :close-on-click-modal="false">
      <div class="import-note">
        支持 UTF-8 CSV。必需列：平台、品类、粉丝量级、标题、内容场景、钩子类型、核心卖点、发布时间、账号编号。
        互动数据列（点赞、收藏、评论）可留空；同一账号最多收录 2 条，标题与发布时间相同的重复样本会自动跳过。
      </div>
      <el-upload drag :show-file-list="false" :auto-upload="false" accept=".csv"
                 :on-change="onFileChange">
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div class="upload-text">把 CSV 拖到这里，或点击选择文件</div>
      </el-upload>

      <div v-if="importResult" class="import-result">
        <div class="import-stats">
          <span>总行数 <strong>{{ importResult.total }}</strong></span>
          <span class="ok">成功 <strong>{{ importResult.success }}</strong></span>
          <span class="warn">跳过 <strong>{{ importResult.skipped }}</strong></span>
          <span class="err">失败 <strong>{{ importResult.failed }}</strong></span>
        </div>
        <div v-if="importResult.errors?.length" class="error-list">
          <div v-for="err in importResult.errors" :key="err.row" class="error-row">
            第 {{ err.row }} 行：{{ err.reason }}
          </div>
        </div>
      </div>

      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :loading="importing" :disabled="!importFile" @click="doImport">
          开始导入
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../api/http'

const dicts = ref({})
const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ keyword: '', platform: '', category: '', page: 1 })

const dialogVisible = ref(false)
const editing = ref(null)
const formRef = ref()
const form = reactive({
  title: '', platform: '', category: '', followerTier: '', scene: '', hook: '',
  sellingPoint: '', publishDate: '', accountRef: '', collectDate: ''
})

const rules = {
  title: [{ required: true, message: '请填写标题', trigger: 'blur' }],
  platform: [{ required: true, message: '请选择平台', trigger: 'change' }],
  category: [{ required: true, message: '请选择品类', trigger: 'change' }],
  followerTier: [{ required: true, message: '请选择粉丝量级', trigger: 'change' }],
  scene: [{ required: true, message: '请选择场景', trigger: 'change' }],
  hook: [{ required: true, message: '请选择钩子', trigger: 'change' }],
  sellingPoint: [{ required: true, message: '请填写核心卖点', trigger: 'blur' }],
  publishDate: [{ required: true, message: '请选择发布时间', trigger: 'change' }]
}

const importVisible = ref(false)
const importing = ref(false)
const importFile = ref(null)
const importResult = ref(null)

function disableFuture(date) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return date.getTime() > today.getTime()
}

async function load() {
  loading.value = true
  try {
    const params = { page: query.page, size: 20 }
    if (query.keyword) params.keyword = query.keyword
    if (query.platform) params.platform = query.platform
    if (query.category) params.category = query.category
    const data = await http.get('/admin/samples', { params })
    rows.value = data.items || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  load()
}
function reset() {
  Object.assign(query, { keyword: '', platform: '', category: '', page: 1 })
  load()
}

function openCreate() {
  editing.value = null
  Object.assign(form, {
    title: '', platform: '', category: '', followerTier: '', scene: '', hook: '',
    sellingPoint: '', publishDate: '', accountRef: '', collectDate: ''
  })
  dialogVisible.value = true
}

async function openEdit(row) {
  const topic = await http.get(`/topics/${row.id}`)
  editing.value = topic
  Object.assign(form, {
    title: topic.title,
    platform: topic.platform,
    category: topic.category,
    followerTier: topic.followerTier,
    scene: topic.scene,
    hook: topic.hook,
    sellingPoint: topic.sellingPoint,
    publishDate: topic.publishDate,
    accountRef: topic.accountRef || '',
    collectDate: topic.collectDate || ''
  })
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = {
      title: form.title,
      platform: form.platform,
      category: form.category,
      followerTier: form.followerTier,
      scene: form.scene,
      hook: form.hook,
      sellingPoint: form.sellingPoint,
      publishDate: form.publishDate,
      accountRef: form.accountRef || null,
      collectDate: form.collectDate || null
    }
    if (editing.value) {
      await http.put(`/admin/samples/${editing.value.id}`, payload)
      ElMessage.success('样本已更新')
    } else {
      await http.post('/admin/samples', payload)
      ElMessage.success('样本已录入')
    }
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function onFileChange(uploadFile) {
  importFile.value = uploadFile.raw
  importResult.value = null
}

async function doImport() {
  if (!importFile.value) return
  importing.value = true
  try {
    const data = new FormData()
    data.append('file', importFile.value)
    importResult.value = await http.post('/admin/samples/import', data, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    ElMessage.success(`导入完成：成功 ${importResult.value.success} 条`)
    load()
  } finally {
    importing.value = false
  }
}

function downloadTemplate() {
  const header = '平台,品类,粉丝量级,标题,内容场景,钩子类型,核心卖点,发布时间,点赞,收藏,评论,采集日期,账号编号'
  const example = '小红书店,服饰,1千–1万,秋季针织开衫三套通勤搭配,通勤穿搭,清单盘点,亲肤不起球、叠穿不臃肿,2026-10-12,860,310,42,2026-10-19,ACC-001'
  const blob = new Blob(['\uFEFF' + header + '\n' + example], { type: 'text/csv;charset=utf-8' })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = '公开样本导入模板.csv'
  link.click()
  URL.revokeObjectURL(link.href)
}

function engagementText(state) {
  return { COMPLETE: '已完整', PARTIAL: '部分缺失', UNAVAILABLE: '不可见' }[state] || '未登记'
}

onMounted(async () => {
  dicts.value = await http.get('/dicts')
  load()
})
</script>

<style scoped>
.topic-title { font-size: 13.5px; font-weight: 550; cursor: pointer; }
.topic-title:hover { color: var(--brand); }
.topic-meta { display: flex; gap: 10px; margin-top: 5px; font-size: 11px; color: var(--muted); }
.pager { display: flex; justify-content: space-between; align-items: center; margin-top: 16px; font-size: 12px; }
.grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
.import-note { font-size: 12px; color: var(--muted); line-height: 1.8; background: #f7faf8; padding: 12px 14px; border-radius: 8px; margin-bottom: 14px; }
.upload-icon { font-size: 34px; color: #a9b7b1; }
.upload-text { font-size: 12.5px; color: var(--muted); margin-top: 8px; }
.import-result { margin-top: 16px; border-top: 1px solid var(--line); padding-top: 14px; }
.import-stats { display: flex; gap: 18px; font-size: 12.5px; }
.import-stats .ok { color: var(--brand); }
.import-stats .warn { color: #b45309; }
.import-stats .err { color: #b91c1c; }
.error-list { margin-top: 10px; max-height: 160px; overflow: auto; font-size: 11.5px; color: #7c2d12; line-height: 1.8; }
</style>
