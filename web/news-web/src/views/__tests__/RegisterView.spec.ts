import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

const { mockRegister, mockMessage } = vi.hoisted(() => ({
  mockRegister: vi.fn(async () => ({ token: 't', uid: 'U1', degraded: false })),
  mockMessage: { success: vi.fn(), warning: vi.fn(), error: vi.fn() }
}))

vi.mock('../../api/request', () => ({
  BizError: class BizError extends Error {},
  request: { post: (...args: unknown[]) => mockRegister(...(args as [])) }
}))

vi.mock('element-plus', () => ({ ElMessage: mockMessage }))

import RegisterView from '../RegisterView.vue'

function makeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: { template: '<div>home</div>' } },
      { path: '/login', name: 'login', component: { template: '<div>login</div>' } },
      { path: '/register', name: 'register', component: { template: '<div>register</div>' } }
    ]
  })
}

const stubs = {
  RouterLink: { props: ['to'], template: '<a><slot /></a>' },
  'el-form': { template: '<form><slot /></form>' },
  'el-form-item': { template: '<div><slot /></div>' },
  'el-input': {
    props: {
      modelValue: { type: String, default: '' },
      type: { type: String, default: 'text' },
      placeholder: { type: String, default: '' },
      size: { type: String, default: '' },
      showPassword: { type: Boolean, default: false }
    },
    emits: ['update:modelValue'],
    template: '<input :value="modelValue" @input="$emit(\'update:modelValue\', $event.target.value)" />'
  },
  'el-button': {
    template: '<button class="submit-btn" @click="$emit(\'click\')"><slot /></button>',
    emits: ['click']
  }
}

async function mountRegister(initialPath: string) {
  const router = makeRouter()
  await router.push(initialPath)
  await router.isReady()
  const wrapper = mount(RegisterView, { global: { plugins: [router], stubs } })
  return { wrapper, router }
}

async function fillAndSubmit(wrapper: VueWrapper, username: string) {
  const inputs = wrapper.findAll('input')
  await inputs[0].setValue(username)
  await inputs[1].setValue('昵称')
  await inputs[2].setValue('Admin@123')
  await inputs[3].setValue('Admin@123')
  await wrapper.find('.submit-btn').trigger('click')
  await flushPromises()
}

describe('RegisterView（图文站）', () => {
  it('注册成功_只提示不自动登录_带账号跳回登录页', async () => {
    mockMessage.success.mockClear()
    const { wrapper, router } = await mountRegister('/register')

    await fillAndSubmit(wrapper, 'newreader')

    expect(mockMessage.success).toHaveBeenCalledWith('注册成功，请登录')
    expect(router.currentRoute.value.name).toBe('login')
    expect(router.currentRoute.value.query.username).toBe('newreader')
  })

  it('从广告带来的 redirect_注册成功后登录页继续保留 redirect', async () => {
    const { wrapper, router } = await mountRegister(
      '/register?redirect=%2Fbind-ad%3Fto%3Dhttp%253A%252F%252F127.0.0.1%253A5173%252Fproduct%252F6'
    )

    await fillAndSubmit(wrapper, 'newreader')

    expect(router.currentRoute.value.name).toBe('login')
    expect(router.currentRoute.value.query.redirect).toBe('/bind-ad?to=http%3A%2F%2F127.0.0.1%3A5173%2Fproduct%2F6')
  })
})
