import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('../layouts/AppLayout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '数据看板' } },
      { path: 'topics', name: 'topics', component: () => import('../views/TopicsView.vue'), meta: { title: '选题库' } },
      { path: 'topics/new', name: 'topic-new', component: () => import('../views/TopicFormView.vue'), meta: { title: '登记选题' } },
      { path: 'topics/:id', name: 'topic-detail', component: () => import('../views/TopicDetailView.vue'), meta: { title: '选题详情' } },
      { path: 'topics/:id/edit', name: 'topic-edit', component: () => import('../views/TopicFormView.vue'), meta: { title: '修改选题' } },
      { path: 'assistant', name: 'assistant', component: () => import('../views/AssistantView.vue'), meta: { title: '智能助手' } },
      { path: 'platform-login', name: 'platform-login', component: () => import('../views/PlatformLoginView.vue'), meta: { title: '平台登录确认' } },
      { path: 'retrieval', name: 'retrieval', component: () => import('../views/RetrievalView.vue'), meta: { title: '相近选题调取' } },
      { path: 'pending', name: 'pending', component: () => import('../views/PendingView.vue'), meta: { title: '待回流' } },
      { path: 'hot-topics', name: 'hot-topics', component: () => import('../views/HotTopicsView.vue'), meta: { title: '热点参考' } },
      { path: 'profile', name: 'profile', component: () => import('../views/ProfileView.vue'), meta: { title: '个人设置' } },
      { path: 'admin/users', name: 'admin-users', component: () => import('../views/admin/UsersView.vue'), meta: { title: '账号管理', admin: true } },
      { path: 'admin/dicts', name: 'admin-dicts', component: () => import('../views/admin/DictsView.vue'), meta: { title: '字段与词表', admin: true } },
      { path: 'admin/samples', name: 'admin-samples', component: () => import('../views/admin/SamplesView.vue'), meta: { title: '公开样本库', admin: true } },
      { path: 'admin/hot-topics', name: 'admin-hot-topics', component: () => import('../views/admin/HotTopicsAdminView.vue'), meta: { title: '热点维护', admin: true } },
      { path: 'admin/logs', name: 'admin-logs', component: () => import('../views/admin/LogsView.vue'), meta: { title: '操作日志', admin: true } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const token = localStorage.getItem('topic_token')
  if (to.meta.public) {
    return token && to.name === 'login' ? '/dashboard' : true
  }
  if (!token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.admin) {
    const user = JSON.parse(localStorage.getItem('topic_user') || 'null')
    if (user?.role !== 'ADMIN') {
      return '/dashboard'
    }
  }
  return true
})

export default router
