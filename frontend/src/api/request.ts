// AI 辅助生成（S3）：真实 HTTP 请求层；认证与交易恢复在对应业务阶段接入。
import axios from 'axios'
import type { Result } from '../types/common'

export const request = axios.create({ baseURL: '/api/v1', timeout: 15000 })

export function describeRequestError(error: unknown): string {
  if (axios.isAxiosError<Result<unknown>>(error)) {
    const body = error.response?.data
    if (body && typeof body.code === 'string' && typeof body.message === 'string') {
      return body.message + (body.requestId ? ' · ' + body.requestId : '')
    }
    return error.response
      ? '服务响应异常（HTTP ' + error.response.status + '）'
      : '无法连接服务，请检查开发环境。'
  }
  return '请求处理失败'
}
