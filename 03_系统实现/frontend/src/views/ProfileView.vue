<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">个人设置</h2>
        <p class="page-desc">查看账号信息并修改登录密码。密码修改后当前会话仍有效，下次登录请使用新密码。</p>
      </div>
    </div>

    <div class="profile-grid">
      <div class="card profile-card" v-loading="loading">
        <div class="avatar">{{ initial }}</div>
        <div class="profile-name">{{ user.displayName }}</div>
        <div class="profile-role">
          <span class="pill" :class="user.role === 'ADMIN' ? 'brand' : ''">
            {{ user.role === 'ADMIN' ? '系统管理员' : '商家账号' }}
          </span>
        </div>
        <div class="profile-rows">
          <div class="profile-row"><span>登录名</span><strong>{{ user.username }}</strong></div>
          <div class="profile-row"><span>状态</span><strong>{{ user.status === 'ENABLED' ? '正常' : '已停用' }}</strong></div>
          <div class="profile-row"><span>最近登录</span><strong>{{ user.lastLoginAt?.replace('T', ' ') || '—' }}</strong></div>
          <div class="profile-row"><span>创建时间</span><strong>{{ user.createdAt?.replace('T', ' ') || '—' }}</strong></div>
        </div>
        <div class="role-note">
          {{ user.role === 'ADMIN'
            ? '管理员可维护账号、词表、公开样本与热点，并可手动重算效果指数。'
            : '商家账号只能维护自己的自建选题与回流数据，公开样本为只读。' }}
        </div>
      </div>

      <div class="card form-card">
        <div class="card-title" style="margin-bottom: 18px">修改密码</div>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large">
          <el-form-item label="旧密码" prop="oldPassword">
            <el-input v-model="form.oldPassword" type="password" show-password placeholder="输入当前密码" />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="form.newPassword" type="password" show-password placeholder="6–32 位，建议字母与数字组合" />
          </el-form-item>
          <el-form-item label="确认新密码" prop="confirm">
            <el-input v-model="form.confirm" type="password" show-password placeholder="再次输入新密码" />
          </el-form-item>
          <el-button type="primary" size="large" :loading="saving" style="width: 100%; margin-top: 6px"
                     @click="submit">
            保存新密码
          </el-button>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const formRef = ref()
const loading = ref(false)
const saving = ref(false)
const user = ref({ ...(auth.user || {}) })
const form = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const initial = computed(() => (user.value.displayName || user.value.username || '?').slice(0, 1))

const rules = {
  oldPassword: [{ required: true, message: '请输入旧密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 32, message: '新密码长度为 6–32 位', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.newPassword) callback(new Error('两次输入的新密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

async function submit() {
  await formRef.value.validate()
  saving.value = true
  try {
    await http.put('/auth/password', { oldPassword: form.oldPassword, newPassword: form.newPassword })
    ElMessage.success('密码已修改')
    formRef.value.resetFields()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    user.value = await http.get('/auth/me')
    auth.fetchMe()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.profile-grid { display: grid; grid-template-columns: 340px minmax(0, 1fr); gap: 16px; align-items: start; }
.profile-card { padding: 28px 24px; text-align: center; }
.avatar { width: 62px; height: 62px; border-radius: 50%; background: var(--ink); color: #fff; font-size: 24px; font-weight: 650; display: flex; align-items: center; justify-content: center; margin: 0 auto 14px; }
.profile-name { font-size: 17px; font-weight: 650; }
.profile-role { margin: 8px 0 20px; }
.profile-rows { text-align: left; border-top: 1px solid var(--line); padding-top: 14px; }
.profile-row { display: flex; justify-content: space-between; padding: 7px 0; font-size: 12.5px; }
.profile-row span { color: var(--muted); }
.role-note { margin-top: 18px; font-size: 11.5px; color: var(--muted); line-height: 1.8; text-align: left; background: #f7faf8; padding: 10px 12px; border-radius: 8px; }
.form-card { padding: 24px 26px; max-width: 520px; }
@media (max-width: 900px) {
  .profile-grid { grid-template-columns: 1fr; }
}
</style>
