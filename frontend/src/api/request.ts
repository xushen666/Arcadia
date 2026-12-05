// AI 辅助生成（S3/S4.1）：统一 Axios 请求层、单 JWT 携带、迟到旧凭证 401 防误清（T07）及网关非 JSON 异常兼容（T33）。
import axios, { type InternalAxiosRequestConfig } from 'axios'
import type { FieldError, Result, ValidationErrors } from '../types/common'

interface ArcadiaRequestConfig extends InternalAxiosRequestConfig {
  _arcadiaSentToken?: string | null
  _skipAuthHeader?: boolean
}

export interface ApiErrorInfo {
  status: number | null
  code: string
  message: string
  requestId: string
  fields: FieldError[]
  data: unknown
  isUnknownOutcome: boolean
}

interface AuthBridge {
  getToken: () => string | null
  onTokenInvalidated: (invalidatedToken: string) => void
}

let authBridge: AuthBridge | null = null

export function configureAuthBridge(bridge: AuthBridge) {
  authBridge = bridge
}

const CREDENTIAL_ERROR_CODES = new Set([
  'UNAUTHENTICATED',
  'TOKEN_INVALID',
  'TOKEN_EXPIRED',
  'TOKEN_REVOKED',
  'TOKEN_INVALIDATED',
  'ACCOUNT_DISABLED',
])

export const request = axios.create({ baseURL: '/api/v1', timeout: 15000 })

request.interceptors.request.use((config: ArcadiaRequestConfig) => {
  const url = config.url || ''
  const isPublicAuthWrite = url === '/auth/register' || url === '/auth/login'
  if (isPublicAuthWrite || config._skipAuthHeader) {
    config._arcadiaSentToken = null
    if (config.headers) {
      delete config.headers.Authorization
    }
    return config
  }
  const token = authBridge?.getToken() ?? null
  config._arcadiaSentToken = token
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`)
  }
  return config
})

request.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError<Result<unknown>>(error)) {
      const cfg = error.config as ArcadiaRequestConfig | undefined
      const status = error.response?.status
      const code = error.response?.data?.code
      const url = cfg?.url || ''
      const sentToken = cfg?._arcadiaSentToken
      // 仅清除该次请求实际携带且仍为当前登录状态的凭证，避免旧请求迟到 401 误清已切换的新凭证（S1.3 §2.5 / T07）
      if (
        status === 401 &&
        url !== '/auth/login' &&
        sentToken &&
        (!code || CREDENTIAL_ERROR_CODES.has(code))
      ) {
        authBridge?.onTokenInvalidated(sentToken)
      }
    }
    return Promise.reject(error)
  },
)

export function extractApiError(error: unknown): ApiErrorInfo {
  if (axios.isAxiosError<Result<unknown>>(error)) {
    const status = error.response?.status ?? null
    const body = error.response?.data
    if (body && typeof body === 'object' && typeof body.code === 'string' && typeof body.message === 'string') {
      const rawData = body.data
      let fields: FieldError[] = []
      if (
        rawData &&
        typeof rawData === 'object' &&
        Array.isArray((rawData as ValidationErrors).fields)
      ) {
        fields = (rawData as ValidationErrors).fields
      }
      return {
        status,
        code: body.code,
        message: body.message,
        requestId: typeof body.requestId === 'string' ? body.requestId : '',
        fields,
        data: rawData,
        isUnknownOutcome: status === null || status >= 500,
      }
    }
    if (status === 413) {
      return {
        status,
        code: 'FILE_TOO_LARGE',
        message: '上传文件或请求体超出服务器限制',
        requestId: '',
        fields: [],
        data: null,
        isUnknownOutcome: false,
      }
    }
    if (status !== null) {
      return {
        status,
        code: `HTTP_${status}`,
        message: `服务响应异常（HTTP ${status}）`,
        requestId: '',
        fields: [],
        data: null,
        isUnknownOutcome: status >= 500,
      }
    }
    return {
      status: null,
      code: 'NETWORK_ERROR',
      message: '网络连接中断或服务不可达，请稍后重试',
      requestId: '',
      fields: [],
      data: null,
      isUnknownOutcome: true,
    }
  }
  return {
    status: null,
    code: 'CLIENT_ERROR',
    message: error instanceof Error ? error.message : '请求处理失败',
    requestId: '',
    fields: [],
    data: null,
    isUnknownOutcome: false,
  }
}

export function describeRequestError(error: unknown): string {
  const info = extractApiError(error)
  if (info.fields.length > 0) {
    const detail = info.fields.map((f) => f.reason).join('；')
    return detail + (info.requestId ? ` · ${info.requestId}` : '')
  }
  return info.message + (info.requestId ? ` · ${info.requestId}` : '')
}
