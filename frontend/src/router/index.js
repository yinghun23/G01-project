import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ROLE_HOME } from '@/constants/dict'

const routes = [
  {
    path: '/login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true, title: '登录' },
  },
  {
    path: '/register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { public: true, title: '注册' },
  },
  {
    path: '/403',
    component: () => import('@/views/Forbidden.vue'),
    meta: { public: true, title: '无权访问' },
  },
  {
    path: '/401',
    component: () => import('@/views/Forbidden.vue'),
    meta: { public: true, title: '请先登录' },
  },
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    children: [
      {
        path: 'reporter/submit',
        component: () => import('@/views/reporter/SubmitTicket.vue'),
        meta: { roles: ['REPORTER'], title: '提交工单' },
      },
      {
        path: 'reporter/tickets',
        component: () => import('@/views/reporter/MyTickets.vue'),
        meta: { roles: ['REPORTER'], title: '我的工单' },
      },
      {
        path: 'reporter/all-tickets',
        component: () => import('@/views/common/AllTickets.vue'),
        meta: { roles: ['REPORTER'], title: '全部工单' },
      },
      {
        path: 'engineer/tickets',
        component: () => import('@/views/engineer/MyTasks.vue'),
        meta: { roles: ['ENGINEER'], title: '我的任务' },
      },
      {
        path: 'engineer/all-tickets',
        component: () => import('@/views/common/AllTickets.vue'),
        meta: { roles: ['ENGINEER'], title: '全部工单' },
      },
      {
        path: 'engineer/profile',
        component: () => import('@/views/engineer/MyProfile.vue'),
        meta: { roles: ['ENGINEER'], title: '我的能力档案' },
      },
      {
        path: 'dispatcher/tickets',
        component: () => import('@/views/dispatcher/TicketList.vue'),
        meta: { roles: ['DISPATCHER'], title: '工单调度' },
      },
      {
        path: 'dispatcher/stats',
        component: () => import('@/views/dispatcher/StatsBoard.vue'),
        meta: { roles: ['DISPATCHER'], title: '统计看板' },
      },
      {
        path: 'dispatcher/master',
        component: () => import('@/views/dispatcher/MasterData.vue'),
        meta: { roles: ['DISPATCHER'], title: '主数据' },
      },
      {
        path: 'dispatcher/audit',
        component: () => import('@/views/dispatcher/UserAudit.vue'),
        meta: { roles: ['DISPATCHER'], title: '账号审核' },
      },
      {
        path: 'dispatcher/users',
        component: () => import('@/views/dispatcher/UserManage.vue'),
        meta: { roles: ['DISPATCHER'], title: '账号管理' },
      },
      {
        path: 'tickets/:id',
        component: () => import('@/views/TicketDetail.vue'),
        meta: { roles: ['REPORTER', 'ENGINEER', 'DISPATCHER'], title: '工单详情' },
      },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  if (to.meta.public) {
    // 已登录用户访问登录/注册/未登录页时，直接回到各自首页
    if (auth.token && auth.user && (to.path === '/login' || to.path === '/register' || to.path === '/401')) {
      return ROLE_HOME[auth.role] || '/'
    }
    return true
  }

  if (!auth.token) {
    // 未登录不是越权（403），而是未认证（401）：先显示“请先登录”，再由用户去登录。
    if (to.path === '/') return { path: '/login' }
    return {
      path: '/401',
      query: {
        from: to.fullPath,
        required: to.meta.roles ? to.meta.roles.join(',') : '',
      },
    }
  }

  if (!auth.user) {
    try {
      await auth.fetchMe()
    } catch (e) {
      auth.clear()
      return {
        path: '/401',
        query: {
          from: to.fullPath,
          required: to.meta.roles ? to.meta.roles.join(',') : '',
        },
      }
    }
  }

  if (to.path === '/') {
    return ROLE_HOME[auth.role] || '/login'
  }

  if (to.meta.roles && !to.meta.roles.includes(auth.role)) {
    return {
      path: '/403',
      query: {
        from: to.fullPath,
        required: to.meta.roles.join(','),
      },
    }
  }

  return true
})

router.afterEach((to) => {
  const base = '智能工单分派助手'
  document.title = to.meta?.title ? `${to.meta.title} · ${base}` : base
})

export default router
