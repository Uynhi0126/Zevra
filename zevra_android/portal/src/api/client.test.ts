import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiRequest } from './client'

describe('apiRequest', () => {
  afterEach(() => {
    sessionStorage.clear()
    vi.restoreAllMocks()
  })

  it('sends the session bearer token and parses JSON', async () => {
    sessionStorage.setItem('zevra.portal.token', 'portal-test-token')
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ value: 7 }), { status: 200, headers: { 'Content-Type': 'application/json' } }),
    ))

    await expect(apiRequest<{ value: number }>('/v1/test')).resolves.toEqual({ value: 7 })
    const requestHeaders = new Headers(vi.mocked(fetch).mock.calls[0][1]?.headers)
    expect(fetch).toHaveBeenCalledWith('/api/v1/test', expect.anything())
    expect(requestHeaders.get('Authorization')).toBe('Bearer portal-test-token')
  })

  it('maps backend validation errors into ApiError with field errors', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({
        success: false,
        error: { code: 'VALIDATION_ERROR', message: 'invalid', fieldErrors: { email: 'Invalid email' } },
      }), { status: 400, headers: { 'Content-Type': 'application/json' } }),
    ))

    await expect(apiRequest('/v1/test')).rejects.toMatchObject({
      name: 'ApiError',
      status: 400,
      code: 'VALIDATION_ERROR',
      fieldErrors: { email: 'Invalid email' },
    })
  })

  it('keeps actionable backend validation details', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({
        error: { code: 'VALIDATION_ERROR', message: 'Missing required information: coordinates.' },
      }), { status: 400, headers: { 'Content-Type': 'application/json' } }),
    ))

    await expect(apiRequest('/v1/test')).rejects.toMatchObject({
      message: 'Dữ liệu chưa hợp lệ. Missing required information: coordinates.',
    })
  })

  it('serializes JSON request bodies exactly once', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ ok: true }), { status: 200, headers: { 'Content-Type': 'application/json' } }),
    )
    vi.stubGlobal('fetch', fetchMock)

    await apiRequest('/v1/test', { method: 'POST', body: { name: 'Test' } })
    const request = fetchMock.mock.calls[0][1] as RequestInit
    expect(new Headers(request.headers).get('Content-Type')).toBe('application/json')
    expect(JSON.parse(String(request.body))).toEqual({ name: 'Test' })
  })

  it('clears the token and emits an unauthorized event on 401', async () => {
    sessionStorage.setItem('zevra.portal.token', 'expired-token')
    const handler = vi.fn()
    window.addEventListener('zevra:unauthorized', handler)
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ error: { code: 'UNAUTHORIZED' } }), { status: 401 }),
    ))

    await expect(apiRequest('/v1/test')).rejects.toBeInstanceOf(ApiError)
    expect(sessionStorage.getItem('zevra.portal.token')).toBeNull()
    expect(handler).toHaveBeenCalledOnce()
    window.removeEventListener('zevra:unauthorized', handler)
  })
})
