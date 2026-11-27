<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">账号管理</h2>
        <p class="page-desc">管理端与商家端账号。停用后该账号无法登录，历史数据保留。</p>
      </div>
      <el-button type="primary" @click="openCreate">
        <el-icon><Plus /></el-icon> 新建账号
      </el-button>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索登录名或显示名" clearable style="width: 260px"
                  @keyup.enter="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" plain @click="search">搜索</el-button>
        <el-button text @click="resetSearch">重置</el-button>
        <div class="spacer"></div>
        <span class="muted" style="font-size: 12px">共 {{ total }} 个账号</span>
      </div>

      <el-table :data="rows" v-loading="loading" style="width: 100%">
        <el-table-column label="账号" min-width="200">
          <template #default="{ row }">
            <div class="user-cell">
              <div class="mini-avatar">{{ row.displayName.slice(0, 1) }}</div>
              <div>
                <div class="user-name">{{ row.displayName }}</div>
                <div class="mono muted" style="font-size: 11px">{{ row.username }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="120">
          <template #default="{ row }">
            <span class="pill" :class="row.role === 'ADMIN' ? 'brand' : ''">
              {{ row.role === 'ADMIN' ? '管理员' : '商家' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="pill" :class="row.status === 'ENABLED' ? '' : 'danger'">
              {{ row.status === 'ENABLED' ? '正常' : '已停用' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" min-width="150">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.lastLoginAt?.replace('T', ' ') || '从未登录' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="150">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.createdAt?.replace('T', ' ') }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" align="right">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openEdit(row)">编辑</el-link>
            <el-link type="primary" :underline="false" style="margin-left: 12px" @click="openReset(row)">重置密码</el-link>
          </template>
        </el-table-column>
        <template #empty><div class="empty-state">没有匹配的账号</div></template>
      </el-table>

      <div class="pager">
        <span class="muted">第 {{ page }} 页</span>
        <el-pagination v-model:current-page="page" layout="prev, pager, next" :page-size="20" :total="total"
                       @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="createVisible" title="新建账号" width="460px" :close-on-click-modal="false">
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-width="82px">
        <el-form-item label="登录名" prop="username">
          <el-input v-model="createForm.username" placeholder="3–32 位字母、数字或下划线" />
        </el-form-item>
        <el-form-item label="显示名" prop="displayName">
          <el-input v-model="createForm.displayName" placeholder="如：小满服饰" />
        </el-form-item>
        <el-form-item label="角色">
          <el-radio-group v-model="createForm.role">
            <el-radio value="MERCHANT">商家</el-radio>
            <el-radio value="ADMIN">管理员</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="初始密码">
          <el-input v-model="createForm.password" placeholder="留空则使用 Topic@2026" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createUser">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" title="编辑账号" width="460px" :close-on-click-modal="false">
      <el-form :model="editForm" label-width="82px">
        <el-form-item label="登录名">
          <el-input :model-value="editing?.username" disabled />
        </el-form-item>
        <el-form-item label="显示名">
          <el-input v-model="editForm.displayName" maxlength="32" />
        </el-form-item>
        <el-form-item label="角色">
          <el-radio-group v-model="editForm.role">
            <el-radio value="MERCHANT">商家</el-radio>
            <el-radio value="ADMIN">管理员</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="editForm.enabled" active-text="正常" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="updateUser">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetVisible" title="重置密码" width="420px" :close-on-click-modal="false">
      <p class="muted" style="font-size: 12.5px; margin-bottom: 14px">
        正在为「{{ editing?.displayName }}（{{ editing?.username }}）」设置新密码。
      </p>
      <el-input v-model="newPassword" show-password placeholder="6–32 位新密码" />
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="resetPassword">确认重置</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="createdVisible" title="账号已创建" width="420px">
      <p style="font-size: 13px; line-height: 1.8">
        请把初始密码交给使用者，并提醒首次登录后修改：
      </p>
      <div class="temp-password">{{ tempPassword }}</div>
      <template #footer>
        <el-button type="primary" @click="createdVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../api/http'

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(1)
const keyword = ref('')

const createVisible = ref(false)
const createRef = ref()
const createForm = reactive({ username: '', displayName: '', password: '', role: 'MERCHANT' })
const createRules = {
  username: [
    { required: true, message: '请填写登录名', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]{3,32}$/, message: '3–32 位字母、数字或下划线', trigger: 'blur' }
  ],
  displayName: [{ required: true, message: '请填写显示名', trigger: 'blur' }]
}

const editVisible = ref(false)
const editing = ref(null)
const editForm = reactive({ displayName: '', role: 'MERCHANT', enabled: true })

const resetVisible = ref(false)
const newPassword = ref('')

const createdVisible = ref(false)
const tempPassword = ref('')

async function load() {
  loading.value = true
  try {
    const data = await http.get('/admin/users', { params: { keyword: keyword.value || undefined, page: page.value, size: 20 } })
    rows.value = data.items || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}
function resetSearch() {
  keyword.value = ''
  search()
}

function openCreate() {
  Object.assign(createForm, { username: '', displayName: '', password: '', role: 'MERCHANT' })
  createVisible.value = true
}

async function createUser() {
  await createRef.value.validate()
  saving.value = true
  try {
    const res = await http.post('/admin/users', { ...createForm })
    createVisible.value = false
    tempPassword.value = res.temporaryPassword
    createdVisible.value = true
    load()
  } finally {
    saving.value = false
  }
}

function openEdit(row) {
  editing.value = row
  Object.assign(editForm, {
    displayName: row.displayName,
    role: row.role,
    enabled: row.status === 'ENABLED'
  })
  editVisible.value = true
}

async function updateUser() {
  saving.value = true
  try {
    await http.put(`/admin/users/${editing.value.id}`, {
      displayName: editForm.displayName,
      role: editForm.role,
      status: editForm.enabled ? 'ENABLED' : 'DISABLED'
    })
    ElMessage.success('已保存')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openReset(row) {
  editing.value = row
  newPassword.value = ''
  resetVisible.value = true
}

async function resetPassword() {
  if (!newPassword.value || newPassword.value.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  saving.value = true
  try {
    await http.put(`/admin/users/${editing.value.id}/password`, { newPassword: newPassword.value })
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.user-cell { display: flex; align-items: center; gap: 10px; }
.mini-avatar { width: 32px; height: 32px; border-radius: 50%; background: #e6f2ee; color: var(--brand); font-weight: 650; display: flex; align-items: center; justify-content: center; font-size: 13px; }
.user-name { font-size: 13px; font-weight: 550; }
.pager { display: flex; justify-content: space-between; align-items: center; margin-top: 16px; font-size: 12px; }
.temp-password { font-family: var(--mono, monospace); font-size: 20px; font-weight: 650; letter-spacing: 0.06em; background: #f2f7f4; padding: 14px; border-radius: 8px; text-align: center; }
</style>
