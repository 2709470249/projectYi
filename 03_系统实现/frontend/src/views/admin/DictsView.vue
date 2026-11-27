<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">字段与词表</h2>
        <p class="page-desc">维护平台、品类、场景、钩子与粉丝量级。停用的选项不再出现在登记与筛选下拉中，历史数据保持不变。</p>
      </div>
      <el-button type="primary" @click="openCreate">
        <el-icon><Plus /></el-icon> 新增词条
      </el-button>
    </div>

    <div class="card">
      <el-tabs v-model="activeType" @tab-change="load">
        <el-tab-pane v-for="tab in tabs" :key="tab.value" :label="tab.label" :name="tab.value" />
      </el-tabs>

      <el-table :data="rows" v-loading="loading" style="width: 100%">
        <el-table-column prop="itemCode" label="编码" width="150">
          <template #default="{ row }"><span class="mono">{{ row.itemCode }}</span></template>
        </el-table-column>
        <el-table-column prop="itemLabel" label="展示标签" min-width="160" />
        <el-table-column prop="sortNo" label="排序" width="80" />
        <el-table-column label="附加信息" min-width="140">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.extraValue || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="160">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.remark || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="启用" width="90">
          <template #default="{ row }">
            <el-switch :model-value="row.enabled === 1" @change="(val) => toggle(row, val)" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="right">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openEdit(row)">编辑</el-link>
          </template>
        </el-table-column>
      </el-table>
      <div class="table-note">
        粉丝量级的排序值决定效果指数分组时由低到高的累计顺序，调整排序会改变分组结果，重算后生效。
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑词条' : '新增词条'" width="460px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="所属类型">
          <el-input :model-value="typeLabel(activeType)" disabled />
        </el-form-item>
        <el-form-item label="编码" prop="itemCode">
          <el-input v-model="form.itemCode" :disabled="Boolean(editing)" placeholder="大写字母、数字或下划线" />
        </el-form-item>
        <el-form-item label="展示标签" prop="itemLabel">
          <el-input v-model="form.itemLabel" maxlength="64" />
        </el-form-item>
        <el-form-item label="排序值">
          <el-input-number v-model="form.sortNo" :min="0" :max="999" style="width: 100%" />
        </el-form-item>
        <el-form-item label="附加信息">
          <el-input v-model="form.extraValue" maxlength="64" placeholder="选填，如量级区间说明" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="200" type="textarea" :rows="2" />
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
import { ElMessage } from 'element-plus'
import http from '../../api/http'

const tabs = [
  { value: 'PLATFORM', label: '平台' },
  { value: 'CATEGORY', label: '品类' },
  { value: 'SCENE', label: '内容场景' },
  { value: 'HOOK', label: '钩子类型' },
  { value: 'FOLLOWER_TIER', label: '粉丝量级' }
]

const activeType = ref('PLATFORM')
const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const dialogVisible = ref(false)
const editing = ref(null)
const formRef = ref()
const form = reactive({ itemCode: '', itemLabel: '', sortNo: 0, extraValue: '', remark: '' })

const rules = {
  itemCode: [
    { required: true, message: '请填写编码', trigger: 'blur' },
    { pattern: /^[A-Z0-9_]{1,32}$/, message: '编码使用大写字母、数字或下划线', trigger: 'blur' }
  ],
  itemLabel: [{ required: true, message: '请填写展示标签', trigger: 'blur' }]
}

function typeLabel(value) {
  return tabs.find(t => t.value === value)?.label || value
}

async function load() {
  loading.value = true
  try {
    rows.value = await http.get('/admin/dict-items', { params: { type: activeType.value } })
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editing.value = null
  Object.assign(form, { itemCode: '', itemLabel: '', sortNo: 0, extraValue: '', remark: '' })
  dialogVisible.value = true
}

function openEdit(row) {
  editing.value = row
  Object.assign(form, {
    itemCode: row.itemCode,
    itemLabel: row.itemLabel,
    sortNo: row.sortNo || 0,
    extraValue: row.extraValue || '',
    remark: row.remark || ''
  })
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = {
      dictType: activeType.value,
      itemCode: form.itemCode,
      itemLabel: form.itemLabel,
      sortNo: form.sortNo,
      extraValue: form.extraValue || null,
      remark: form.remark || null,
      enabled: editing.value ? editing.value.enabled : 1
    }
    if (editing.value) {
      await http.put(`/admin/dict-items/${editing.value.id}`, payload)
    } else {
      await http.post('/admin/dict-items', payload)
    }
    ElMessage.success('已保存')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row, enabled) {
  try {
    await http.put(`/admin/dict-items/${row.id}`, {
      dictType: row.dictType,
      itemCode: row.itemCode,
      itemLabel: row.itemLabel,
      sortNo: row.sortNo,
      extraValue: row.extraValue,
      remark: row.remark,
      enabled: enabled ? 1 : 0
    })
    ElMessage.success(enabled ? '已启用' : '已停用')
    load()
  } catch {
    // 失败提示由拦截器处理
  }
}

onMounted(load)
</script>

<style scoped>
.table-note { margin-top: 14px; font-size: 11.5px; color: var(--muted); line-height: 1.7; padding: 10px 12px; background: #f8faf8; border-radius: 8px; }
</style>
