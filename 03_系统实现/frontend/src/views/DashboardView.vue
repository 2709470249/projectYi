<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">{{ greeting }}</h2>
        <p class="page-desc">
          效果指数表示同平台、同品类、同粉丝量级内的相对位置，不是绝对分数；样本不足 8 条时标记为未定级。
        </p>
      </div>
      <div class="head-actions">
        <el-button v-if="auth.isAdmin" :loading="recomputing" @click="recompute">重算指数</el-button>
        <el-button type="primary" @click="$router.push('/topics/new')">
          <el-icon><Plus /></el-icon> 登记选题
        </el-button>
      </div>
    </div>

    <div class="stat-grid" v-loading="loading">
      <div class="stat">
        <div class="stat-label">{{ auth.isAdmin ? '全部选题' : '我的选题' }}</div>
        <div class="stat-value">{{ summary.topicTotal ?? 0 }}</div>
        <div class="stat-foot">正常状态 {{ summary.activeTotal ?? 0 }} 条</div>
      </div>
      <div class="stat">
        <div class="stat-label">已完整回流</div>
        <div class="stat-value">{{ summary.returnedComplete ?? 0 }}</div>
        <div class="stat-foot">部分缺失 {{ summary.returnedPartial ?? 0 }} 条</div>
      </div>
      <div class="stat">
        <div class="stat-label">待回流</div>
        <div class="stat-value">{{ summary.pendingReturn ?? 0 }}</div>
        <div class="stat-foot">发布满 7 天且未完整登记</div>
      </div>
      <div class="stat">
        <div class="stat-label">未定级</div>
        <div class="stat-value">{{ summary.undetermined ?? 0 }}</div>
        <div class="stat-foot">所在组完整数据不足 8 条</div>
      </div>
    </div>

    <div class="split-2" style="margin-top: 16px;">
      <div class="card">
        <div class="card-head-row">
          <div>
            <h3 class="card-title" style="margin-bottom: 4px;">组内效果分布</h3>
            <div class="muted" style="font-size: 12px;">{{ distribution.groupDesc || '暂无可展示的分组' }}</div>
          </div>
          <div class="group-meta" v-if="distribution.groupN">
            <span class="pill brand">组内 {{ distribution.groupN }} 条</span>
            <span v-if="distribution.undetermined" class="pill amber">未定级 {{ distribution.undetermined }} 条</span>
          </div>
        </div>
        <div ref="chartRef" class="chart-box"></div>
        <div class="bucket-note">
          <span v-for="b in distribution.buckets || []" :key="b.label">
            {{ b.label }}：{{ b.count }}
          </span>
        </div>
      </div>

      <div class="card">
        <div class="card-head-row">
          <h3 class="card-title" style="margin: 0;">待回流提醒</h3>
          <el-link type="primary" :underline="false" @click="$router.push('/pending')">全部</el-link>
        </div>
        <div v-if="pending.length" class="pending-list">
          <div v-for="item in pending.slice(0, 5)" :key="item.topicId" class="pending-item"
               @click="$router.push(`/topics/${item.topicId}`)">
            <div class="pending-title">{{ item.title }}</div>
            <div class="pending-meta">
              <span class="mono">{{ item.code }}</span>
              <span>{{ item.categoryLabel }}</span>
              <span>已发布 {{ item.daysSincePublish }} 天</span>
            </div>
          </div>
        </div>
        <div v-else class="empty-state">当前没有待回流选题</div>
        <div class="batch-foot" v-if="summary.lastBatchAt">
          最近一次指数计算：{{ summary.lastBatchAt }}
        </div>
      </div>
    </div>

    <div class="card" style="margin-top: 16px;">
      <div class="card-head-row">
        <h3 class="card-title" style="margin: 0;">组内排名明细</h3>
        <span class="muted" style="font-size: 12px;">按效果指数从高到低</span>
      </div>
      <el-table :data="distribution.items || []" style="width: 100%" :show-header="true">
        <el-table-column prop="code" label="编号" width="110">
          <template #default="{ row }"><span class="mono">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="260" show-overflow-tooltip />
        <el-table-column prop="rawE" label="效果值 E" width="110" align="right">
          <template #default="{ row }">{{ row.rawE?.toLocaleString() }}</template>
        </el-table-column>
        <el-table-column label="效果指数" width="120" align="right">
          <template #default="{ row }">
            <strong :class="row.ei >= 70 ? 'ei-high' : 'ei-normal'">{{ row.ei ?? '—' }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="90">
          <template #default="{ row }">
            <span v-if="row.mine" class="pill brand">我的</span>
            <span v-else class="pill gray">样本</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="right">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="$router.push(`/topics/${row.id}`)">查看</el-link>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-state">暂无可展示的指数数据</div>
        </template>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import http from '../api/http'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const recomputing = ref(false)
const summary = ref({})
const distribution = ref({})
const pending = ref([])
const chartRef = ref()
let chart

const greeting = computed(() => {
  const hour = new Date().getHours()
  const part = hour < 11 ? '上午好' : hour < 14 ? '中午好' : hour < 18 ? '下午好' : '晚上好'
  return `${part}，${auth.displayName}`
})

async function load() {
  loading.value = true
  try {
    const [s, d, p] = await Promise.all([
      http.get('/dashboard/summary'),
      http.get('/dashboard/distribution'),
      http.get('/engagements/pending')
    ])
    summary.value = s || {}
    distribution.value = d || {}
    pending.value = p || []
    await nextTick()
    renderChart()
  } finally {
    loading.value = false
  }
}

function renderChart() {
  if (!chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)
  const buckets = distribution.value.buckets || []
  chart.setOption({
    grid: { left: 18, right: 18, top: 26, bottom: 26, containLabel: true },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    xAxis: {
      type: 'category',
      data: buckets.map(b => b.label),
      axisTick: { show: false },
      axisLine: { lineStyle: { color: '#dfe6e2' } },
      axisLabel: { color: '#7b8783', fontSize: 11 }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#eef2ef' } },
      axisLabel: { color: '#9aa5a1', fontSize: 11 }
    },
    series: [{
      type: 'bar',
      data: buckets.map(b => b.count),
      barWidth: '44%',
      itemStyle: {
        borderRadius: [6, 6, 0, 0],
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#1c8b7f' },
          { offset: 1, color: '#7cc7bb' }
        ])
      },
      label: { show: true, position: 'top', color: '#4d5a56', fontSize: 11 }
    }]
  }, true)
}

function resize() { chart?.resize() }

async function recompute() {
  recomputing.value = true
  try {
    const data = await http.post('/admin/scores/recompute')
    ElMessage.success(`已生成批次 #${data.batchId}`)
    await load()
  } finally {
    recomputing.value = false
  }
}

onMounted(() => {
  load()
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  chart?.dispose()
})
</script>

<style scoped>
.head-actions { display: flex; gap: 10px; }
.card-head-row { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; margin-bottom: 12px; }
.group-meta { display: flex; gap: 6px; flex-wrap: wrap; }
.bucket-note { display: flex; flex-wrap: wrap; gap: 14px; font-size: 11.5px; color: var(--muted); margin-top: 6px; }
.pending-list { display: flex; flex-direction: column; }
.pending-item { padding: 11px 2px; border-bottom: 1px solid #eef2ef; cursor: pointer; }
.pending-item:last-child { border-bottom: none; }
.pending-item:hover .pending-title { color: var(--brand); }
.pending-title { font-size: 13px; font-weight: 550; line-height: 1.5; }
.pending-meta { display: flex; gap: 12px; font-size: 11px; color: var(--muted); margin-top: 4px; }
.batch-foot { border-top: 1px dashed var(--line); padding-top: 10px; margin-top: 8px; font-size: 11px; color: var(--muted); }
.ei-high { color: var(--brand); font-size: 15px; }
.ei-normal { color: var(--ink); font-size: 15px; }
</style>
