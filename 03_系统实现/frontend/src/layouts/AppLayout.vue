<template>
  <div class="shell">
    <aside class="sidebar" :class="{ collapsed, 'mobile-open': mobileOpen }">
      <div class="brand" @click="$router.push('/dashboard')">
        <div class="brand-mark">选</div>
        <div v-if="!collapsed" class="brand-text">
          <strong>选题库</strong>
          <span>TOPIC STUDIO</span>
        </div>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu :default-active="activeMenu" :collapse="collapsed" :collapse-transition="false" router>
          <template v-for="group in menus" :key="group.label">
            <div v-if="!collapsed" class="menu-group">{{ group.label }}</div>
            <el-menu-item v-for="item in group.items" :key="item.path" :index="item.path">
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>{{ item.title }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>

      <div class="side-foot">
        <div v-if="!collapsed" class="role-note">
          <span class="dot"></span>
          {{ auth.isAdmin ? '管理员视图' : '商家视图' }}
        </div>
        <el-button text class="collapse-btn" @click="collapsed = !collapsed">
          <el-icon><Expand v-if="collapsed" /><Fold v-else /></el-icon>
          <span v-if="!collapsed">收起菜单</span>
        </el-button>
      </div>
    </aside>

    <div v-if="mobileOpen" class="sidebar-mask" @click="mobileOpen = false"></div>

    <div class="main">
      <header class="topbar">
        <div class="topbar-left">
          <el-button text class="mobile-toggle" @click="mobileOpen = true">
            <el-icon><Menu /></el-icon>
          </el-button>
          <div>
            <div class="crumb">选题库 / {{ route.meta.title || '工作台' }}</div>
            <h1 class="top-title">{{ route.meta.title || '工作台' }}</h1>
          </div>
        </div>
        <div class="topbar-right">
          <div class="today">{{ todayText }}</div>
          <el-dropdown trigger="click" @command="handleCommand">
            <div class="user-chip">
              <div class="avatar">{{ initial }}</div>
              <div class="user-meta">
                <span class="name">{{ auth.displayName }}</span>
                <span class="role">{{ auth.isAdmin ? '管理员' : '商家' }}</span>
              </div>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人设置</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const collapsed = ref(false)
const mobileOpen = ref(false)

const merchantMenus = [
  {
    label: '工作台',
    items: [
      { path: '/dashboard', title: '数据看板', icon: 'DataLine' },
      { path: '/topics', title: '选题库', icon: 'Collection' },
      { path: '/topics/new', title: '登记选题', icon: 'EditPen' }
    ]
  },
  {
    label: '内容决策',
    items: [
      { path: '/assistant', title: '智能助手', icon: 'MagicStick' },
      { path: '/platform-login', title: '平台登录确认', icon: 'Key' },
      { path: '/retrieval', title: '相近选题调取', icon: 'Aim' },
      { path: '/pending', title: '待回流', icon: 'Clock' },
      { path: '/hot-topics', title: '热点参考', icon: 'TrendCharts' }
    ]
  }
]

const adminMenus = [
  {
    label: '系统管理',
    items: [
      { path: '/admin/users', title: '账号管理', icon: 'User' },
      { path: '/admin/dicts', title: '字段与词表', icon: 'Grid' },
      { path: '/admin/samples', title: '公开样本库', icon: 'Files' },
      { path: '/admin/hot-topics', title: '热点维护', icon: 'Sunny' },
      { path: '/admin/logs', title: '操作日志', icon: 'Tickets' }
    ]
  }
]

const menus = computed(() => auth.isAdmin ? [...merchantMenus, ...adminMenus] : merchantMenus)

const activeMenu = computed(() => {
  if (route.path.startsWith('/topics/') && route.path !== '/topics/new') {
    return '/topics'
  }
  return route.path
})

const initial = computed(() => (auth.displayName || 'U').slice(0, 1))

const todayText = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric', month: 'long', day: 'numeric', weekday: 'short'
}).format(new Date())

function handleCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
  } else if (command === 'logout') {
    auth.logout().then(() => router.push('/login'))
  }
}

watch(() => route.path, () => { mobileOpen.value = false })

onMounted(() => {
  if (auth.token) {
    auth.fetchMe().catch(() => {})
  }
})
</script>

<style scoped>
.shell {
  min-height: 100vh;
  background: var(--paper);
}

.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  width: 236px;
  background: #12201d;
  color: #e8efec;
  display: flex;
  flex-direction: column;
  z-index: 30;
  transition: width .2s ease;
}

.sidebar.collapsed { width: 76px; }

.brand {
  height: 76px;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 0 18px;
  cursor: pointer;
  border-bottom: 1px solid rgba(255,255,255,.08);
}

.brand-mark {
  width: 36px;
  height: 36px;
  flex: none;
  border-radius: 10px;
  background: #1c8b7f;
  color: #fff;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  box-shadow: 0 5px 14px rgba(28,139,127,.35);
}

.brand-text { display: flex; flex-direction: column; line-height: 1.2; }
.brand-text strong { font-size: 16px; letter-spacing: .04em; }
.brand-text span { font-size: 9px; letter-spacing: .18em; color: #7fa39b; margin-top: 3px; }

.menu-scroll { flex: 1; padding: 10px 0; }

.menu-group {
  padding: 16px 22px 6px;
  font-size: 10.5px;
  letter-spacing: .16em;
  color: #6c8a82;
}

:deep(.el-menu) {
  background: transparent;
  border-right: none;
  padding: 0 10px;
}

:deep(.el-menu-item) {
  height: 42px;
  border-radius: 9px;
  margin: 3px 0;
  color: #b8ccc6;
  font-size: 13.5px;
}

:deep(.el-menu-item .el-icon) { color: #7fa39b; }

:deep(.el-menu-item:hover) {
  background: rgba(255,255,255,.055);
  color: #fff;
}

:deep(.el-menu-item.is-active) {
  background: #1b3a34;
  color: #fff;
}

:deep(.el-menu-item.is-active .el-icon) { color: #4fd1bf; }

.side-foot {
  border-top: 1px solid rgba(255,255,255,.08);
  padding: 12px 14px 16px;
}

.role-note {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 11.5px;
  color: #89a69f;
  padding: 4px 8px 10px;
}

.dot { width: 6px; height: 6px; border-radius: 50%; background: #4fd1bf; }

.collapse-btn { color: #7fa39b; width: 100%; justify-content: flex-start; padding-left: 9px; }
.collapse-btn:hover { color: #fff; background: transparent; }

.main {
  margin-left: 236px;
  min-height: 100vh;
  transition: margin-left .2s ease;
}

.sidebar.collapsed + .main { margin-left: 76px; }

.topbar {
  height: 76px;
  background: rgba(245,247,244,.92);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 30px;
  position: sticky;
  top: 0;
  z-index: 20;
}

.crumb { font-size: 11px; color: var(--muted); letter-spacing: .04em; }
.top-title { margin: 3px 0 0; font-size: 19px; font-weight: 650; letter-spacing: -.01em; }

.topbar-left { display: flex; align-items: center; gap: 8px; }
.mobile-toggle { display: none; }

.topbar-right { display: flex; align-items: center; gap: 18px; }
.today { font-size: 12px; color: var(--muted); }

.user-chip {
  display: flex;
  align-items: center;
  gap: 9px;
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 999px;
  padding: 5px 11px 5px 6px;
  cursor: pointer;
}

.avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: var(--brand-soft);
  color: var(--brand-dark);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 650;
}

.user-meta { display: flex; flex-direction: column; line-height: 1.2; }
.user-meta .name { font-size: 12.5px; font-weight: 600; }
.user-meta .role { font-size: 10px; color: var(--muted); margin-top: 2px; }

.content { min-height: calc(100vh - 76px); }

.fade-enter-active, .fade-leave-active { transition: opacity .16s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

.sidebar-mask { display: none; }

@media (max-width: 900px) {
  .sidebar { transform: translateX(-100%); width: 236px; }
  .sidebar.mobile-open { transform: translateX(0); }
  .sidebar.collapsed { width: 236px; }
  .main, .sidebar.collapsed + .main { margin-left: 0; }
  .mobile-toggle { display: inline-flex; }
  .sidebar-mask {
    display: block;
    position: fixed;
    inset: 0;
    background: rgba(10,16,14,.45);
    z-index: 25;
  }
  .today { display: none; }
  .topbar { padding: 0 16px; }
}
</style>
