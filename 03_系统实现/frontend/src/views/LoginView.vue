<template>
  <div class="login-wrap">
    <section class="brand-panel">
      <div class="brand-top">
        <div class="mark">选</div>
        <div>
          <div class="name">选题库</div>
          <div class="en">TOPIC STUDIO</div>
        </div>
      </div>

      <div class="hero">
        <div class="eyebrow">电商营销内容 · 选题管理</div>
        <h1>把有效的选题经验<br />留下来、比出来、再用一次。</h1>
        <p>
          登记内容选题，采集发布后第 7 天互动数据，在同一平台、品类与粉丝量级内计算效果指数；
          下一次调取相近案例时，直接看到它当时的相对位置。
        </p>
      </div>

      <div class="metrics">
        <div class="metric">
          <span class="num">3</span>
          <span class="label">互动指标<br />点赞 · 收藏 · 评论</span>
        </div>
        <div class="metric">
          <span class="num">8</span>
          <span class="label">组内门槛<br />完整数据条数</span>
        </div>
        <div class="metric">
          <span class="num">D+7</span>
          <span class="label">固定采集时点<br />发布后第 7 天</span>
        </div>
      </div>

      <div class="brand-foot">
        上海杉达学院 · 信息科学与技术学院 · 本科毕业设计
      </div>
    </section>

    <section class="form-panel">
      <div class="form-card">
        <h2>登录系统</h2>
        <p class="hint">使用管理员或商家账号进入对应工作台。</p>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
          <el-form-item label="账号" prop="username">
            <el-input v-model="form.username" size="large" placeholder="请输入账号" autocomplete="username">
              <template #prefix><el-icon><User /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" size="large" type="password" show-password
                      placeholder="请输入密码" autocomplete="current-password" @keyup.enter="submit">
              <template #prefix><el-icon><Lock /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">
            进入系统
          </el-button>
        </el-form>

        <div class="demo">
          <div class="demo-title">演示账号</div>
          <div class="demo-row">
            <button type="button" class="demo-chip" @click="fill('admin', 'Admin@123')">
              <span>管理员</span><b>admin / Admin@123</b>
            </button>
            <button type="button" class="demo-chip" @click="fill('merchant', 'Shop@123')">
              <span>商家</span><b>merchant / Shop@123</b>
            </button>
          </div>
        </div>
      </div>
      <div class="copyright">毕业设计演示系统 · 数据均为演示样本</div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

function fill(username, password) {
  form.username = username
  form.password = password
}

async function submit() {
  if (loading.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await auth.login(form)
      ElMessage.success('登录成功')
      router.replace(route.query.redirect || '/dashboard')
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-wrap {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(420px, .95fr);
  background: #f7f8f6;
}

.brand-panel {
  background:
    radial-gradient(circle at 82% 12%, rgba(79, 209, 191, .18), transparent 38%),
    radial-gradient(circle at 12% 88%, rgba(201, 138, 46, .12), transparent 36%),
    #11201c;
  color: #eaf2ef;
  padding: 44px 58px 36px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  position: relative;
  overflow: hidden;
}

.brand-panel::after {
  content: "";
  position: absolute;
  right: -160px;
  bottom: -160px;
  width: 520px;
  height: 520px;
  border: 1px solid rgba(255,255,255,.08);
  border-radius: 50%;
  box-shadow: 0 0 0 60px rgba(255,255,255,.02), 0 0 0 130px rgba(255,255,255,.015);
}

.brand-top { display: flex; align-items: center; gap: 12px; }
.mark {
  width: 42px; height: 42px; border-radius: 12px; background: #1c8b7f;
  display: flex; align-items: center; justify-content: center;
  font-size: 21px; font-weight: 700; color: #fff;
  box-shadow: 0 8px 24px rgba(28,139,127,.4);
}
.name { font-size: 17px; font-weight: 650; letter-spacing: .06em; }
.en { font-size: 9px; letter-spacing: .22em; color: #7fa39b; margin-top: 2px; }

.hero { max-width: 560px; margin-top: 8vh; position: relative; z-index: 1; }
.eyebrow { font-size: 12px; letter-spacing: .18em; color: #6fb3a7; margin-bottom: 18px; }
.hero h1 { font-size: 42px; line-height: 1.28; letter-spacing: -.02em; margin: 0 0 24px; font-weight: 650; }
.hero p { font-size: 14px; line-height: 1.95; color: #a9c1ba; margin: 0; max-width: 480px; }

.metrics {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 22px;
  margin-top: 48px;
  border-top: 1px solid rgba(255,255,255,.1);
  padding-top: 26px;
  position: relative;
  z-index: 1;
}
.metric { display: flex; flex-direction: column; gap: 8px; }
.metric .num { font-size: 27px; font-weight: 700; color: #4fd1bf; letter-spacing: -.02em; }
.metric .label { font-size: 11.5px; line-height: 1.7; color: #87a49d; }

.brand-foot { font-size: 11px; color: #6b8780; letter-spacing: .04em; position: relative; z-index: 1; }

.form-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  padding: 40px;
}

.form-card { width: 100%; max-width: 380px; }
.form-card h2 { font-size: 26px; margin: 0 0 8px; letter-spacing: -.02em; }
.hint { color: var(--muted); font-size: 13px; margin: 0 0 30px; }

.submit { width: 100%; margin-top: 4px; height: 44px; font-size: 14px; }

.demo { margin-top: 30px; border-top: 1px dashed var(--line); padding-top: 20px; }
.demo-title { font-size: 11.5px; color: var(--muted); letter-spacing: .08em; margin-bottom: 10px; }
.demo-row { display: grid; gap: 9px; }
.demo-chip {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 10px;
  padding: 9px 12px;
  cursor: pointer;
  font-family: inherit;
  transition: .15s ease;
}
.demo-chip:hover { border-color: #9dc9c1; background: #f7fbfa; }
.demo-chip span { font-size: 12px; color: var(--ink-soft); }
.demo-chip b { font-size: 11px; color: var(--muted); font-weight: 500; }

.copyright { margin-top: 34px; font-size: 10.5px; color: #a8b1ad; letter-spacing: .04em; }

@media (max-width: 980px) {
  .login-wrap { grid-template-columns: 1fr; }
  .brand-panel { display: none; }
  .form-panel { min-height: 100vh; }
}
</style>
