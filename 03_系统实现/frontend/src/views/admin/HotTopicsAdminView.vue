<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">热点维护</h2>
        <p class="page-desc">维护公开热点参考与切入角度。仅在有效期内且状态为启用的热点会展示给商家。</p>
      </div>
      <el-button type="primary" @click="openCreate">
        <el-icon><Plus /></el-icon> 新增热点
      </el-button>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" style="width: 100%">
        <el-table-column label="热点方向" min-width="280">
          <template #default="{ row }">
            <div class="hot-title">{{ row.title }}</div>
            <div class="hot-angle">{{ row.angle || '未填写参考角度' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="平台 / 品类" width="150">
          <template #default="{ row }">
            <div>{{ row.platformLabel || '全平台' }}</div>
            <div class="muted" style="font-size: 11px">{{ row.categoryLabel || '全品类' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="有效期" width="210">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">
              {{ row.validFrom || '不限' }} 至 {{ row.validTo || '长期' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <span class="pill" :class="row.status === 'ENABLED' ? 'brand' : 'gray'">
              {{ row.status === 'ENABLED' ? '启用' : '已停用' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="right">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openEdit(row)">编辑</el-link>
            <el-link v-if="row.status === 'ENABLED'" type="danger" :underline="false" style="margin-left: 12px"
                     @click="disable(row)">停用</el-link>
            <el-link v-if="row.sourceUrl" type="primary" :underline="false" style="margin-left: 12px"
                     :href="row.sourceUrl" target="_blank">来源</el-link>
          </template>
        </el-table-column>
        <template #empty><div class="empty-state">尚未维护热点</div></template>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑热点' : '新增热点'" width="540px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="120" show-word-limit placeholder="如：秋季通勤穿搭清单" />
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="平台">
            <el-select v-model="form.platform" placeholder="不限平台" clearable style="width: 100%">
              <el-option v-for="o in dicts.PLATFORM" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="品类">
            <el-select v-model="form.category" placeholder="不限品类" clearable style="width: 100%">
              <el-option v-for="o in dicts.CATEGORY" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="生效日期">
            <el-date-picker v-model="form.validFrom" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="失效日期">
            <el-date-picker v-model="form.validTo" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <el-form-item label="参考角度">
          <el-input v-model="form.angle" type="textarea" :rows="3" maxlength="200" show-word-limit
                    placeholder="说明可以怎么切入，不要照抄竞品文案" />
        </el-form-item>
        <el-form-item label="来源链接">
          <el-input v-model="form.sourceUrl" maxlength="300" placeholder="选填，http(s) 地址" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
        </el-form-item>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../api/http'

const dicts = ref({})
const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const dialogVisible = ref(false)
const editing = ref(null)
const formRef = ref()
const form = reactive({
  title: '', platform: '', category: '', angle: '', sourceUrl: '',
  validFrom: '', validTo: '', enabled: true
})

const rules = {
  title: [{ required: true, message: '请填写标题', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    rows.value = await http.get('/admin/hot-topics')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editing.value = null
  Object.assign(form, { title: '', platform: '', category: '', angle: '', sourceUrl: '', validFrom: '', validTo: '', enabled: true })
  dialogVisible.value = true
}

function openEdit(row) {
  editing.value = row
  Object.assign(form, {
    title: row.title,
    platform: row.platform || '',
    category: row.category || '',
    angle: row.angle || '',
    sourceUrl: row.sourceUrl || '',
    validFrom: row.validFrom || '',
    validTo: row.validTo || '',
    enabled: row.status === 'ENABLED'
  })
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  if (form.validFrom && form.validTo && form.validFrom > form.validTo) {
    ElMessage.warning('失效日期不能早于生效日期')
    return
  }
  saving.value = true
  try {
    const payload = {
      title: form.title,
      platform: form.platform || null,
      category: form.category || null,
      angle: form.angle || null,
      sourceUrl: form.sourceUrl || null,
      validFrom: form.validFrom || null,
      validTo: form.validTo || null,
      status: form.enabled ? 'ENABLED' : 'DISABLED'
    }
    if (editing.value) {
      await http.put(`/admin/hot-topics/${editing.value.id}`, payload)
    } else {
      await http.post('/admin/hot-topics', payload)
    }
    ElMessage.success('已保存')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function disable(row) {
  await ElMessageBox.confirm(`确认停用「${row.title}」？停用后商家端不再展示。`, '停用热点', {
    confirmButtonText: '确认停用', cancelButtonText: '取消', type: 'warning'
  })
  await http.delete(`/admin/hot-topics/${row.id}`)
  ElMessage.success('已停用')
  load()
}

onMounted(async () => {
  dicts.value = await http.get('/dicts')
  load()
})
</script>

<style scoped>
.hot-title { font-size: 13.5px; font-weight: 550; }
.hot-angle { font-size: 11.5px; color: var(--muted); line-height: 1.6; margin-top: 4px; }
.grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
</style>
