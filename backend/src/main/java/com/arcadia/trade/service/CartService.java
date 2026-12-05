package com.arcadia.trade.service;
// AI 辅助生成（S4.4）。
import java.time.*;
import java.math.*;
import java.util.*;
import com.arcadia.trade.dto.*;
import com.arcadia.trade.vo.*;
import com.arcadia.trade.entity.*;
import com.arcadia.trade.enums.*;
import com.arcadia.common.result.PageResult;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.*;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
import static com.arcadia.common.web.ApiParamSupport.toInstant;
public interface CartService {
 CartResultVO list(long uid); CartItemVO add(long uid,long gid);void remove(long uid,long gid);void clear(long uid);
 Set<Long> cartIds(long uid,List<Long> ids);void removePurchased(long uid,List<Long> ids);
}
