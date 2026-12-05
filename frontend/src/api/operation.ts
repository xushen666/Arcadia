// AI 辅助生成（S4.6）：API-52～55。
import { request } from './request'
import type { Result,PageResult } from '../types/common'
import type { ReportQuery,Overview,SalesReport,BrowseReport,ActivityLog,ActivityQuery } from '../types/operation'
function body<T>(r:Result<T>):T {if(r.code!=='SUCCESS'||r.data==null)throw new Error('服务响应格式异常');return r.data}
export const fetchOverview=async(params:Omit<ReportQuery,'limit'>)=>body((await request.get<Result<Overview>>('/admin/statistics/overview',{params})).data)
export const fetchSalesReport=async(params:ReportQuery)=>body((await request.get<Result<SalesReport>>('/admin/statistics/sales-report',{params})).data)
export const fetchBrowseReport=async(params:ReportQuery)=>body((await request.get<Result<BrowseReport>>('/admin/statistics/browse-ranking',{params})).data)
export const fetchActivityLogs=async(params:ActivityQuery)=>body((await request.get<Result<PageResult<ActivityLog>>>('/admin/activity-logs',{params})).data)
