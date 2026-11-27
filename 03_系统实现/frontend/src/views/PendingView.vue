<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">待回流</h2>
        <p class="page-desc">发布满 7 天且尚未完整登记互动数据的选题。补齐三项数据后，系统会自动重算当期效果指数。</p>
      </div>
      <el-button :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon> 刷新
      </el-button>
    </div>

    <div class="stat-row">
      <div class="stat-card">
        <span class="stat-label">待回流</span>
        <span class="stat-value">{{ summary.pending || 0 }}</span>
        <span class="stat-note">已到第 7 天，等待登记</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">已完整</span>
        <span class="stat-value">{{ summary.complete || 0 }}</span>
        <span class="stat-note">三项齐全，已进入评分</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">部分缺失</span>
        <span class="stat-value amber-text">{{ summary.partial || 0 }}</span>
        <span class="stat-note">补齐后可再次保存</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">整条不可见</span>
        <span class="stat-value muted-text">{{ summary.unavailable || 0 }}</span>
        <span class="stat-note">不纳入计算</span>
      </div>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" style="width: 100%">
        <el-table-column label="选题" min-width="300">
          <template #default="{ row }">
            <div class="topic-title" @click="$router.push(`/topics/${row.topicId}`)">{{ row.title }}</div>
            <div class="topic-meta">
              <span class="mono">{{ row.code }}</span>
              <span>{{ row.platformLabel }} · {{ row.categoryLabel }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="publishDate" label="发布时间" width="115" />
        <el-table-column label="已发布" width="105">
          <template #default="{ row }">
            <span :class="{ 'amber-text': row.daysSincePublish > 14 }">{{ row.daysSincePublish }} 天</span>
          </template>
        </el-table-column>
        <el-table-column label="当前状态" width="120">
          <template #default="{ row }">
            <span class="pill" :class="row.engagementState === 'PARTIAL' ? 'amber' : row.engagementState === 'UNAVAILABLE' ? 'danger' : 'gray'">
              {{ stateText(row.engagementState) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain @click="openDialog(row)">登记回流</el-button>
            <el-link type="primary" :underline="false" style="margin-left: 12px" @click="$router.push(`/topics/${row.topicId}`)">
              详情
            </el-link>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-state">当前没有待回流的选题，已全部处理。</div>
        </template>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" title="登记第 7 天互动数据" width="480px" :close-on-click-modal="false">
      <div v-if="current" class="dialog-topic">
        <div class="topic-title">{{ current.title }}</div>
        <div class="topic-meta">
          <span class="mono">{{ current.code }}</span>
          <span>发布于 {{ current.publishDate }}</span>
        </div>
      </div>
      <el-form :model="form" label-width="82px">
        <el-form-item label="采集日期">
          <el-date-picker v-model="form.collectedOn" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="整条不可见">
          <el-switch v-model="form.unavailable" />
          <span class="muted" style="margin-left: 10px; font-size: 12px">已删除或无法查看时打开</span>
        </el-form-item>
        <template v-if="!form.unavailable">
          <el-form-item label="点赞">
            <el-input-number v-model="form.likes" :min="0" :controls="false" placeholder="可留空" style="width: 100%" />
          </el-form-item>
          <el-form-item label="收藏">
            <el-input-number v-model="form.collects" :min="0" :controls="false" placeholder="可留空" style="width: 100%" />
          </el-form-item>
          <el-form-item label="评论">
            <el-input-number v-model="form.comments" :min="0" :controls="false" placeholder="可留空" style="width: 100%" />
          </el-form-item>
          <div class="dialog-tip">三项齐全则立即重算指数；只填部分会保存为「部分缺失」，不进入评分。</div>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api/http'

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const summary = ref({})
const dialogVisible = ref(false)
const current = ref(null)
const form = reactive({ collectedOn: '', likes: null, collects: null, comments: null, unavailable: false })

async function load() {
  loading.value = true
  try {
    const [list, sum] = await Promise.all([
      http.get('/engagements/pending'),
      http.get('/engagements/summary')
    ])
    rows.value = list || []
    summary.value = sum || {}
  } finally {
    loading.value = false
  }
}

function openDialog(row) {
  current.value = row
  Object.assign(form, {
    collectedOn: new Date().toISOString().slice(0, 10),
    likes: null, collects: null, comments: null, unavailable: false
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.unavailable && form.likes == null && form.collects == null && form.comments == null) {
    ElMessage.warning('至少填写一项互动数据，或打开「整条不可见」')
    return
  }
  saving.value = true
  try {
    const payload = {
      dayOffset: 7,
      collectedOn: form.collectedOn,
      likes: form.unavailable ? null : form.likes,
      collects: form.unavailable ? null : form.collects,
      comments: form.unavailable ? null : form.comments,
      unavailable: form.unavailable
    }
    const res = await http.put(`/topics/${current.value.topicId}/engagement`, payload)
    dialogVisible.value = false
    if (res.reason) {
      ElMessage.info(res.reason)
    } else {
      ElMessage.success('已保存并重算指数')
    }
    load()
  } finally {
    saving.value = false
  }
}

function stateText(state) {
  return { PARTIAL: '部分缺失', UNAVAILABLE: '整条不可见' }[state] || '尚未登记'
}

onMounted(load)
</script>

<style scoped>
.stat-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.stat-card { background: #fff; border: 1px solid var(--line); border-radius: 10px; padding: 16px 18px; display: flex; flex-direction: column; gap: 5px; }
.stat-label { font-size: 11.5px; color: var(--muted); }
.stat-value { font-size: 26px; font-weight: 700; letter-spacing: -0.02em; line-height: 1.15; }
.stat-note { font-size: 11px; color: var(--muted); }
.amber-text { color: #b45309; }
.muted-text { color: var(--muted); }
.topic-title { font-size: 13.5px; font-weight: 550; cursor: pointer; }
.topic-title:hover { color: var(--brand); }
.topic-meta { display: flex; gap: 10px; margin-top: 5px; font-size: 11px; color: var(--muted); }
.dialog-topic { background: #f7faf8; border-radius: 8px; padding: 12px 14px; margin-bottom: 16px; }
.dialog-tip { font-size: 12px; color: var(--muted); line-height: 1.7; }
@media (max-width: 900px) {
  .stat-row { grid-template-columns: 1fr 1fr; }
}
</style>
