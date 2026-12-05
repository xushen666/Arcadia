// AI 辅助生成（S4.1）：User 模块 API 封装（API-01～API-11）。
import { request } from './request'
import type { ID, PageResult, Result } from '../types/common'
import type {
  AdminUser,
  AvatarResult,
  ChangePasswordPayload,
  LoginPayload,
  LoginResult,
  RegisterPayload,
  UpdateProfilePayload,
  UpdateUserStatusPayload,
  UserProfile,
  UserQueryParams,
} from '../types/user'

export async function registerPlayer(payload: RegisterPayload): Promise<UserProfile> {
  const { data } = await request.post<Result<UserProfile>>('/auth/register', payload)
  return data.data!
}

export async function loginAccount(payload: LoginPayload): Promise<LoginResult> {
  const { data } = await request.post<Result<LoginResult>>('/auth/login', payload)
  return data.data!
}

export async function logoutAccount(): Promise<void> {
  await request.post<Result<null>>('/auth/logout')
}

export async function fetchMyProfile(): Promise<UserProfile> {
  const { data } = await request.get<Result<UserProfile>>('/me/profile')
  return data.data!
}

export async function updateMyProfile(payload: UpdateProfilePayload): Promise<UserProfile> {
  const { data } = await request.patch<Result<UserProfile>>('/me/profile', payload)
  return data.data!
}

export async function changeMyPassword(payload: ChangePasswordPayload): Promise<void> {
  await request.put<Result<null>>('/me/password', payload)
}

export async function uploadMyAvatar(file: File): Promise<AvatarResult> {
  const form = new FormData()
  form.append('file', file)
  const { data } = await request.put<Result<AvatarResult>>('/me/avatar', form)
  return data.data!
}

export async function deleteMyAvatar(): Promise<void> {
  await request.delete<Result<null>>('/me/avatar')
}

export async function fetchAdminUsers(params: UserQueryParams): Promise<PageResult<AdminUser>> {
  const { data } = await request.get<Result<PageResult<AdminUser>>>('/admin/users', { params })
  return data.data!
}

export async function fetchAdminUserDetail(userId: ID): Promise<AdminUser> {
  const { data } = await request.get<Result<AdminUser>>(`/admin/users/${encodeURIComponent(userId)}`)
  return data.data!
}

export async function updateAdminUserStatus(
  userId: ID,
  payload: UpdateUserStatusPayload,
): Promise<AdminUser> {
  const { data } = await request.patch<Result<AdminUser>>(
    `/admin/users/${encodeURIComponent(userId)}/status`,
    payload,
  )
  return data.data!
}
