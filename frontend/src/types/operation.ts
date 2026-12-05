// AI 辅助生成（S4.6）。
export interface ReportRange {startDate:string;endDate:string;timezone:string}
export interface ReportQuery {startDate?:string;endDate?:string;timezone?:string;limit?:number}
export interface Overview {range:ReportRange;registeredPlayers:number;onSaleGames:number;simulatedRevenue:string;completedOrders:number;gamesSold:number}
export interface SalesDay {date:string;simulatedRevenue:string;completedOrders:number;gamesSold:number}
export interface GameSales {gameId:string;gameName:string;gamesSold:number;simulatedRevenue:string}
export interface CategorySales {categoryId:string;categoryName:string;gamesSold:number;simulatedRevenue:string}
export interface SalesReport {range:ReportRange;trend:SalesDay[];gameRanking:GameSales[];categorySales:CategorySales[]}
export interface BrowseRank {gameId:string;gameName:string;viewCount:number}
export interface BrowseReport {range:ReportRange;ranking:BrowseRank[]}
export type ActivityType='VIEW'|'PURCHASE'
export interface ActivityLog {id:string;userId:string|null;username:string|null;gameId:string;gameName:string;actionType:ActivityType;orderNo:string|null;createdAt:string}
export interface ActivityQuery {userId?:string;gameId?:string;actionType?:ActivityType;startAt?:string;endAt?:string;page:number;pageSize:number;sortBy?:'CREATED_AT'}
