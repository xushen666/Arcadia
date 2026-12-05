// AI 辅助生成（S4.5）：API-56～58。
import { request } from './request'
import type { Result,PageResult } from '../types/common'
import type { EmailTask,EmailTaskDetail,EmailTaskQuery } from '../types/notification'
export const fetchEmailTasks=async(params:EmailTaskQuery)=>(await request.get<Result<PageResult<EmailTask>>>('/admin/email-tasks',{params})).data.data!
export const fetchEmailTask=async(id:string)=>(await request.get<Result<EmailTaskDetail>>('/admin/email-tasks/'+encodeURIComponent(id))).data.data!
export const retryEmailTask=async(id:string)=>(await request.post<Result<EmailTask>>('/admin/email-tasks/'+encodeURIComponent(id)+'/retry')).data.data!
