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
import com.arcadia.library.dto.LibraryQueryDTO;
public interface LibraryService {
    PageResult<LibraryItemVO> list(long userId,LibraryQueryDTO query);
    LibraryDetailVO detail(long userId,long gameId);
    boolean owned(long userId,long gameId);
    boolean ownedLocked(long userId,long gameId);
    Set<Long> ownedIds(long userId,List<Long> gameIds);
    void grant(long userId,long gameId,long orderItemId,LocalDateTime at);
}
