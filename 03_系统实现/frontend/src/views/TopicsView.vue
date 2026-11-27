<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">选题库</h2>
        <p class="page-desc">自建选题与公开样本统一检索；商家只能看到自己的自建选题和全部公开样本。</p>
      </div>
      <div style="display: flex; gap: 10px;">
        <el-button :loading="exporting" @click="exportCsv">
          <el-icon><Download /></el-icon> 导出 CSV
        </el-button>
        <el-button type="primary" @click="$router.push('/topics/new')">
          <el-icon><Plus /></el-icon> 登记选题
        </el-button>
      </div>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="搜索标题或核心卖点" clearable style="width: 230px"
                  @keyup.enter="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="query.platform" placeholder="平台" clearable style="width: 112px">
          <el-option v-for="o in dicts.PLATFORM" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-select v-model="query.category" placeholder="品类" clearable style="width: 126px">
          <el-option v-for="o in dicts.CATEGORY" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-select v-model="query.followerTier" placeholder="粉丝量级" clearable style="width: 130px">
          <el-option v-for="o in dicts.FOLLOWER_TIER" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-select v-model="query.scene" placeholder="场景" clearable style="width: 112px">
          <el-option v-for="o in dicts.SCENE" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-select v-model="query.hook" placeholder="钩子" clearable style="width: 112px">
          <el-option v-for="o in dicts.HOOK" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-select v-model="query.source" placeholder="来源" clearable style="width: 104px">
          <el-option label="我的选题" value="SELF" />
          <el-option label="公开样本" value="SAMPLE" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 104px">
          <el-option label="正常" value="ACTIVE" />
          <el-option label="已归档" value="ARCHIVED" />
        </el-select>
        <el-button type="primary" plain @click="search">筛选</el-button>
        <el-button text @click="reset">重置</el-button>
        <div class="spacer"></div>
        <el-checkbox v-model="query.mine" @change="search">只看我的</el-checkbox>
      </div>

      <el-table :data="rows" v-loading="loading" style="width: 100%" @row-dblclick="openDetail">
        <el-table-column label="选题" min-width="300">
          <template #default="{ row }">
            <div class="topic-cell">
              <div class="topic-title" @click="openDetail(row)">{{ row.title }}</div>
              <div class="topic-meta">
                <span class="mono">{{ row.code }}</span>
                <span class="pill" :class="row.source === 'SAMPLE' ? 'gray' : 'brand'">
                  {{ row.source === 'SAMPLE' ? '公开样本' : '自建' }}
                </span>
                <span>{{ row.sceneLabel }} · {{ row.hookLabel }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="平台 / 品类" width="150">
          <template #default="{ row }">
            <div>{{ row.platformLabel }}</div>
            <div class="muted" style="font-size: 11px;">{{ row.categoryLabel }} · {{ row.followerTierLabel }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="publishDate" label="发布时间" width="112" />
        <el-table-column label="回流" width="108">
          <template #default="{ row }">
            <span class="pill" :class="engagementClass(row.engagementState)">
              {{ engagementText(row.engagementState) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="效果指数" width="100" align="right">
          <template #default="{ row }">
            <template v-if="row.latestScore && row.latestScore.state === 'RANKED'">
              <strong class="score-num">{{ row.latestScore.ei }}</strong>
              <span class="muted" style="font-size: 10px;"> /100</span>
            </template>
            <span v-else-if="row.engagementState === 'COMPLETE'" class="pill amber">未定级</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="84">
          <template #default="{ row }">
            <span class="pill" :class="row.status === 'ACTIVE' ? '' : 'gray'">
              {{ row.status === 'ACTIVE' ? '正常' : '已归档' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="132" fixed="right" align="right">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openDetail(row)">详情</el-link>
            <el-dropdown trigger="click" style="margin-left: 10px" @command="(cmd) => handleCommand(cmd, row)">
              <el-link type="primary" :underline="false">更多<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-link>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="similar">找相近案例</el-dropdown-item>
                  <el-dropdown-item v-if="canEdit(row)" command="edit">修改</el-dropdown-item>
                  <el-dropdown-item v-if="canEdit(row) && row.status === 'ACTIVE'" command="archive" divided>归档</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-state">没有符合条件的选题，试试调整筛选条件</div>
        </template>
      </el-table>

      <div class="pager">
        <span class="muted">共 {{ total }} 条</span>
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          layout="prev, pager, next, sizes"
          :page-sizes="[10, 20, 50]"
          :total="total"
          @current-change="load"
          @size-change="search"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http, { downloadCsv } from '../api/http'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(false)
const exporting = ref(false)
const rows = ref([])
const total = ref(0)
const dicts = ref({})

const query = reactive({
  keyword: '', platform: '', category: '', followerTier: '', scene: '', hook: '',
  source: '', status: '', mine: false, page: 1, size: 20
})

function params() {
  const result = { ...query }
  if (!result.mine) delete result.mine
  Object.keys(result).forEach(k => {
    if (result[k] === '' || result[k] === null) delete result[k]
  })
  return result
}

async function load() {
  loading.value = true
  try {
    const data = await http.get('/topics', { params: params() })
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
  Object.assign(query, {
    keyword: '', platform: '', category: '', followerTier: '', scene: '', hook: '',
    source: '', status: '', mine: false, page: 1, size: 20
  })
  load()
}

async function exportCsv() {
  exporting.value = true
  try {
    const p = params()
    delete p.page
    delete p.size
    await downloadCsv('/topics/export', p, '选题库导出.csv')
    ElMessage.success('已导出当前筛选结果')
  } finally {
    exporting.value = false
  }
}

function openDetail(row) {
  router.push(`/topics/${row.id}`)
}

function canEdit(row) {
  return row.source === 'SELF' && (row.mine || auth.isAdmin) || (row.source === 'SAMPLE' && auth.isAdmin)
}

async function handleCommand(cmd, row) {
  if (cmd === 'edit') {
    router.push(`/topics/${row.id}/edit`)
  } else if (cmd === 'similar') {
    router.push({ path: '/retrieval', query: { topicId: row.id } })
  } else if (cmd === 'archive') {
    await ElMessageBox.confirm(`确认归档「${row.title}」？归档后不会出现在新的调取结果中。`, '归档选题', {
      confirmButtonText: '确认归档', cancelButtonText: '取消', type: 'warning'
    })
    await http.post(`/topics/${row.id}/archive`)
    ElMessage.success('已归档')
    load()
  }
}

function engagementText(state) {
  return { COMPLETE: '已完整', PARTIAL: '部分缺失', UNAVAILABLE: '不可见' }[state] || '未登记'
}
function engagementClass(state) {
  return { COMPLETE: 'brand', PARTIAL: 'amber', UNAVAILABLE: 'danger' }[state] || 'gray'
}

onMounted(async () => {
  dicts.value = await http.get('/dicts')
  load()
})
</script>

<style scoped>
.topic-cell { padding: 2px 0; }
.topic-title { font-size: 13.5px; font-weight: 550; line-height: 1.5; cursor: pointer; }
.topic-title:hover { color: var(--brand); }
.topic-meta { display: flex; align-items: center; gap: 8px; margin-top: 5px; font-size: 11px; color: var(--muted); }
.score-num { color: var(--brand); font-size: 15px; }
.pager { display: flex; justify-content: space-between; align-items: center; margin-top: 16px; font-size: 12px; }
</style>
