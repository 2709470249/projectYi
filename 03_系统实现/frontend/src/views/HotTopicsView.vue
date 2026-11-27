<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">热点参考</h2>
        <p class="page-desc">由管理员维护的公开热点与切入角度，仅作选题灵感，不代表平台实时热榜。</p>
      </div>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-select v-model="platform" placeholder="全部平台" clearable style="width: 130px" @change="load">
          <el-option v-for="o in dicts.PLATFORM" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-select v-model="category" placeholder="全部品类" clearable style="width: 130px" @change="load">
          <el-option v-for="o in dicts.CATEGORY" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <span class="muted" style="font-size: 12px">共 {{ rows.length }} 条有效热点</span>
      </div>

      <div v-loading="loading" class="hot-grid">
        <div v-for="item in rows" :key="item.id" class="hot-card">
          <div class="hot-top">
            <span class="pill brand">{{ item.platformLabel }}</span>
            <span class="pill">{{ item.categoryLabel }}</span>
          </div>
          <div class="hot-title">{{ item.title }}</div>
          <div class="hot-angle">{{ item.angle }}</div>
          <div class="hot-foot">
            <span class="muted" style="font-size: 11px">
              有效期 {{ item.validFrom || '—' }} 至 {{ item.validTo || '长期' }}
            </span>
            <el-link v-if="item.sourceUrl" type="primary" :underline="false" :href="item.sourceUrl" target="_blank">
              查看来源
            </el-link>
          </div>
        </div>
        <div v-if="!loading && !rows.length" class="empty-state" style="grid-column: 1 / -1; padding: 40px 0">
          当前筛选下暂无有效热点
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http from '../api/http'

const dicts = ref({})
const loading = ref(false)
const rows = ref([])
const platform = ref('')
const category = ref('')

async function load() {
  loading.value = true
  try {
    const params = {}
    if (platform.value) params.platform = platform.value
    if (category.value) params.category = category.value
    rows.value = await http.get('/hot-topics', { params })
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  dicts.value = await http.get('/dicts')
  load()
})
</script>

<style scoped>
.hot-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 14px; margin-top: 4px; }
.hot-card { border: 1px solid var(--line); border-radius: 10px; padding: 16px 18px; display: flex; flex-direction: column; gap: 10px; background: #fff; transition: border-color .15s, transform .15s; }
.hot-card:hover { border-color: #b9d8d1; transform: translateY(-1px); }
.hot-top { display: flex; gap: 6px; }
.hot-title { font-size: 14px; font-weight: 600; line-height: 1.5; }
.hot-angle { font-size: 12.5px; color: #556; line-height: 1.75; flex: 1; }
.hot-foot { display: flex; justify-content: space-between; align-items: center; border-top: 1px dashed var(--line); padding-top: 10px; }
</style>
