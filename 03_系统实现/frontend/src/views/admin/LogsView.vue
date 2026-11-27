<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">操作日志</h2>
        <p class="page-desc">记录登录、选题维护、回流登记、样本导入与调取行为，便于追溯与论文数据说明。</p>
      </div>
    </div>

    <div class="card">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="操作日志" name="operation">
          <div class="toolbar">
            <el-input v-model="opQuery.keyword" placeholder="搜索操作人或内容摘要" clearable style="width: 260px"
                      @keyup.enter="loadOperations">
              <template #prefix><el-icon><Search /></el-icon></template>
            </el-input>
            <el-select v-model="opQuery.action" placeholder="操作类型" clearable style="width: 170px">
              <el-option v-for="item in actions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
            <el-button type="primary" plain @click="loadOperations">查询</el-button>
            <el-button text @click="resetOperations">重置</el-button>
            <div class="spacer"></div>
            <span class="muted" style="font-size: 12px">共 {{ opTotal }} 条</span>
          </div>

          <el-table :data="operations" v-loading="opLoading" style="width: 100%">
            <el-table-column label="时间" width="160">
              <template #default="{ row }">
                <span class="muted" style="font-size: 12px">{{ row.createdAt?.replace('T', ' ') }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="username" label="操作人" width="120" />
            <el-table-column label="操作" width="150">
              <template #default="{ row }">
                <span class="pill">{{ actionText(row.action) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="对象" width="150">
              <template #default="{ row }">
                <span class="muted" style="font-size: 12px">
                  {{ row.targetType || '—' }}{{ row.targetId ? ' · ' + row.targetId : '' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="summary" label="摘要" min-width="240" />
            <el-table-column prop="ip" label="IP" width="130">
              <template #default="{ row }">
                <span class="muted" style="font-size: 11px">{{ row.ip || '—' }}</span>
              </template>
            </el-table-column>
            <template #empty><div class="empty-state">暂无操作日志</div></template>
          </el-table>

          <div class="pager">
            <span class="muted">第 {{ opQuery.page }} 页</span>
            <el-pagination v-model:current-page="opQuery.page" layout="prev, pager, next" :page-size="20"
                           :total="opTotal" @current-change="loadOperations" />
          </div>
        </el-tab-pane>

        <el-tab-pane label="调取日志" name="retrieval">
          <div class="toolbar">
            <span class="muted" style="font-size: 12px">每次调取都会记录条件、召回与展示数量，便于核对结果可复现性。</span>
            <div class="spacer"></div>
            <el-button :loading="retrievalLoading" @click="loadRetrievals">
              <el-icon><Refresh /></el-icon> 刷新
            </el-button>
          </div>

          <el-table :data="retrievals" v-loading="retrievalLoading" style="width: 100%">
            <el-table-column label="时间" width="160">
              <template #default="{ row }">
                <span class="muted" style="font-size: 12px">{{ row.createdAt?.replace('T', ' ') }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="username" label="用户" width="110" />
            <el-table-column label="路径" width="110">
              <template #default="{ row }">
                <span class="pill" :class="row.mode === 'SAME_CATEGORY' ? 'brand' : 'amber'">
                  {{ row.mode === 'SAME_CATEGORY' ? '同品类' : '跨品类' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="条件" min-width="300">
              <template #default="{ row }">
                <div class="cond-line">
                  <span v-if="row.platformLabel">平台：{{ row.platformLabel }}</span>
                  <span v-if="row.categoryLabel">品类：{{ row.categoryLabel }}</span>
                  <span v-if="row.sceneLabel">场景：{{ row.sceneLabel }}</span>
                  <span v-if="row.hookLabel">钩子：{{ row.hookLabel }}</span>
                </div>
                <div v-if="row.sellingPoint || row.keyword" class="cond-sub">
                  {{ row.sellingPoint || '' }}{{ row.sellingPoint && row.keyword ? ' · ' : '' }}{{ row.keyword || '' }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="召回 / 展示" width="110" align="center">
              <template #default="{ row }">
                <strong>{{ row.candidateCount }}</strong> / {{ row.resultCount }}
              </template>
            </el-table-column>
            <el-table-column label="耗时" width="90" align="right">
              <template #default="{ row }">
                <span class="muted" style="font-size: 12px">{{ row.tookMs }} ms</span>
              </template>
            </el-table-column>
            <template #empty><div class="empty-state">暂无调取记录</div></template>
          </el-table>

          <div class="pager">
            <span class="muted">第 {{ retQuery.page }} 页</span>
            <el-pagination v-model:current-page="retQuery.page" layout="prev, pager, next" :page-size="20"
                           :total="retTotal" @current-change="loadRetrievals" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import http from '../../api/http'

const activeTab = ref('operation')

const operations = ref([])
const opLoading = ref(false)
const opTotal = ref(0)
const opQuery = reactive({ keyword: '', action: '', page: 1 })

const retrievals = ref([])
const retrievalLoading = ref(false)
const retTotal = ref(0)
const retQuery = reactive({ page: 1 })

const actions = [
  { value: 'LOGIN', label: '登录' },
  { value: 'LOGOUT', label: '退出登录' },
  { value: 'TOPIC_CREATE', label: '登记选题' },
  { value: 'TOPIC_UPDATE', label: '修改选题' },
  { value: 'TOPIC_ARCHIVE', label: '归档选题' },
  { value: 'ENGAGEMENT_SAVE', label: '登记回流' },
  { value: 'SAMPLE_CREATE', label: '录入样本' },
  { value: 'SAMPLE_IMPORT', label: '导入样本' },
  { value: 'SCORE_RECOMPUTE', label: '重算指数' },
  { value: 'USER_CREATE', label: '新建账号' },
  { value: 'USER_UPDATE', label: '修改账号' },
  { value: 'PASSWORD_RESET', label: '重置密码' }
]

function actionText(action) {
  return actions.find(a => a.value === action)?.label || action
}

async function loadOperations() {
  opLoading.value = true
  try {
    const params = { page: opQuery.page, size: 20 }
    if (opQuery.keyword) params.keyword = opQuery.keyword
    if (opQuery.action) params.action = opQuery.action
    const data = await http.get('/admin/operation-logs', { params })
    operations.value = data.items || []
    opTotal.value = data.total || 0
  } finally {
    opLoading.value = false
  }
}

function resetOperations() {
  Object.assign(opQuery, { keyword: '', action: '', page: 1 })
  loadOperations()
}

async function loadRetrievals() {
  retrievalLoading.value = true
  try {
    const data = await http.get('/retrieval/logs', { params: { page: retQuery.page, size: 20 } })
    retrievals.value = data.items || []
    retTotal.value = data.total || 0
  } finally {
    retrievalLoading.value = false
  }
}

watch(activeTab, (tab) => {
  if (tab === 'retrieval') loadRetrievals()
})

onMounted(loadOperations)
</script>

<style scoped>
.pager { display: flex; justify-content: space-between; align-items: center; margin-top: 16px; font-size: 12px; }
.cond-line { display: flex; flex-wrap: wrap; gap: 10px; font-size: 12px; }
.cond-sub { font-size: 11px; color: var(--muted); margin-top: 4px; line-height: 1.6; }
</style>
