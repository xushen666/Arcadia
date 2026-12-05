package com.arcadia.library.service;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import java.time.*;
import java.util.*;
import com.arcadia.common.result.*;
import com.arcadia.catalog.vo.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.library.vo.*;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
import com.arcadia.library.dto.WishlistQueryDTO;
public interface WishlistService {
    PageResult<WishlistItemVO> list(long userId,WishlistQueryDTO query);
    WishlistItemVO add(long userId,long gameId);
    void remove(long userId,long gameId);
    Set<Long> wishlistedIds(long userId,List<Long> gameIds);
    void removePurchased(long userId,List<Long> gameIds);
}
