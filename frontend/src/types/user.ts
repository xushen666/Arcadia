// AI 辅助生成（S4.1）：User 模块接口数据模型（严格对应 S1.3 §4.4–4.8、§5.1）。
import type { ID, Time } from './common'

export type UserRole = 'PLAYER' | 'ADMIN'
export type UserStatus = 'ACTIVE' | 'DISABLED'
export type IdentifierType = 'USERNAME' | 'EMAIL'

export interface UserBrief {
  id: ID
  username: string
  nickname: string
  role: UserRole
  avatarUrl: string | null
}

export interface UserProfile extends UserBrief {
  email: string
  createdAt: Time
  lastLoginAt: Time | null
}

export interface LoginResult {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: UserBrief
}

export interface AvatarResult {
  avatarUrl: string
}

export interface AdminUser extends UserProfile {
  status: UserStatus
  updatedAt: Time
}

export interface CustomerBrief {
  id: ID
  username: string
  nickname: string
}

export interface RegisterPayload {
  username: string
  email: string
  password: string
  nickname?: string
}

export interface LoginPayload {
  identifier: string
  identifierType: IdentifierType
  password: string
}

export interface UpdateProfilePayload {
  nickname: string
}

export interface ChangePasswordPayload {
  oldPassword: string
  newPassword: string
}

export interface UserQueryParams {
  keyword?: string
  status?: UserStatus
  startAt?: Time
  endAt?: Time
  page?: number
  pageSize?: number
  sortBy?: 'CREATED_AT' | 'LAST_LOGIN_AT'
}

export interface UpdateUserStatusPayload {
  status: UserStatus
}
