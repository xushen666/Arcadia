package com.arcadia.catalog.service;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.vo.*;
import com.arcadia.common.result.PageResult;
// AI 辅助生成（S4.2）：公开、管理及内部商品投影。
public interface GameQueryService {
    HomeResultVO home();
    PageResult<GameCardVO> list(GameQueryDTO query);
    GameDetailVO detail(long gameId,Long viewerId);
    PageResult<AdminGameCardVO> adminList(AdminGameQueryDTO query);
    AdminGameDetailVO adminDetail(long gameId);
    RelatedGameVO related(long gameId);
    void invalidate(long gameId);
}
