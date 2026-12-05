// AI 辅助生成（S3）：统一接口模型，ID 和金额不得使用 number 表示。
export type ID = string
export type Money = string
export type TotalMoney = string
export type DateString = string
export type Time = string

export interface Result<T> {
  code: string
  message: string
  data: T | null
  requestId: string
}

export interface PageResult<T> {
  items: T[]
  total: number
  page: number
  pageSize: number
  totalPages: number
}

export interface FieldError {
  field: string
  reason: string
}

export interface ValidationErrors {
  fields: FieldError[]
}
