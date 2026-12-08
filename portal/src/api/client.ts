export type FieldErrors = Record<string, string>

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly fieldErrors: FieldErrors

  constructor(
    message: string,
    status: number,
    code: string,
    fieldErrors: FieldErrors = {},
  ) {
    super(message)
    this.status = status
    this.code = code
    this.fieldErrors = fieldErrors
    this.name = 'ApiError'
  }
}

interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown
  auth?: boolean
  token?: string
}

interface ApiErrorBody {
  success?: boolean
  error?: {
    code?: string
    message?: string
    fieldErrors?: FieldErrors | null
  }
}

const apiBase = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')

function messageFor(status: number, code: string, backendMessage?: string): string {
  if (status === 401) return 'Thông tin đăng nhập không hợp lệ hoặc phiên đã hết hạn.'
  if (status === 403 || code === 'ACCESS_DENIED') return 'Bạn không có quyền thực hiện thao tác này.'
  if (code === 'VALIDATION_ERROR') {
    return backendMessage
      ? `Dữ liệu chưa hợp lệ. ${backendMessage}`
      : 'Dữ liệu chưa hợp lệ. Vui lòng kiểm tra các trường.'
  }
  if (code === 'EMAIL_ALREADY_EXISTS') return 'Email này đã được sử dụng.'
  if (code === 'INVALID_STATE') return 'Trạng thái hiện tại không cho phép thao tác này.'
  if (code === 'NOT_FOUND') return 'Không tìm thấy dữ liệu yêu cầu.'
  if (status === 0) return 'Không thể kết nối máy chủ. Vui lòng thử lại.'
  if (backendMessage && status < 500) return backendMessage
  return 'Máy chủ chưa thể hoàn tất yêu cầu. Vui lòng thử lại.'
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { auth = true, token, body, headers, ...requestOptions } = options
  const requestHeaders = new Headers(headers)
  requestHeaders.set('Accept', 'application/json')
  if (body !== undefined) requestHeaders.set('Content-Type', 'application/json')
  const accessToken = token ?? (auth ? sessionStorage.getItem('zevra.portal.token') : null)
  if (accessToken) requestHeaders.set('Authorization', `Bearer ${accessToken}`)

  let response: Response
  try {
    response = await fetch(`${apiBase}${path}`, {
      ...requestOptions,
      headers: requestHeaders,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(messageFor(0, 'NETWORK_ERROR'), 0, 'NETWORK_ERROR')
  }

  if (response.status === 204) return undefined as T

  let payload: unknown
  try {
    payload = await response.json()
  } catch {
    throw new ApiError('Máy chủ trả về dữ liệu không hợp lệ.', response.status, 'INVALID_RESPONSE')
  }

  if (!response.ok) {
    const errorBody = payload as ApiErrorBody
    const code = errorBody.error?.code || 'REQUEST_FAILED'
    if (response.status === 401 && auth) {
      sessionStorage.removeItem('zevra.portal.token')
      window.dispatchEvent(new Event('zevra:unauthorized'))
    }
    throw new ApiError(
      messageFor(response.status, code, errorBody.error?.message),
      response.status,
      code,
      errorBody.error?.fieldErrors ?? {},
    )
  }

  return payload as T
}

export function queryString(values: Record<string, string | number | undefined>): string {
  const query = new URLSearchParams()
  Object.entries(values).forEach(([key, value]) => {
    if (value !== undefined && value !== '') query.set(key, String(value))
  })
  const encoded = query.toString()
  return encoded ? `?${encoded}` : ''
}
