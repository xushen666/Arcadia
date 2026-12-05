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
import com.arcadia.catalog.entity.Game;
public interface CheckoutService{
    QuoteVO quote(long uid,List<Long> ids);
    QuoteVO lockedQuote(long uid,List<Long> ids);
    void checkLocked(long uid,List<Game> games,List<Long> requested);
}
