package com.arcadia.catalog.controller;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.web.ApiParamSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.*;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
// AI 辅助生成（S4.2）：只接受契约中的查询字段，数组使用重复参数，不接受逗号拼接。
final class CatalogRequestParams {
    private final HttpServletRequest request;
    CatalogRequestParams(HttpServletRequest request,String... allowed){
        this.request=request;
        ApiParamSupport.assertNoRequestBody(request);
        if(!Set.of(allowed).containsAll(request.getParameterMap().keySet()))throw error(ErrorCode.INVALID_PARAMETER);
    }
    String one(String name){
        String[] raw=request.getParameterValues(name);
        if(raw==null)return null;
        if(raw.length!=1)throw ApiParamSupport.invalidField(name,"不允许重复参数");
        return raw[0];
    }
    String keyword(){return ApiParamSupport.normalizeOptionalKeyword(one("keyword"));}
    List<Long> ids(String name){
        String[] raw=request.getParameterValues(name);
        return com.arcadia.catalog.service.impl.CatalogRules.ids(raw==null?null:Arrays.asList(raw),name,20,false);
    }
    int integer(String name,int fallback){
        String raw=one(name);if(raw==null)return fallback;
        try{if(!raw.matches("[0-9]+"))throw new NumberFormatException();return Integer.parseInt(raw);}
        catch(NumberFormatException e){throw ApiParamSupport.invalidField(name,"无效整数");}
    }
    int page(){int p=integer("page",1);ApiParamSupport.validatePagination(p,pageSize());return p;}
    int pageSize(){int s=integer("pageSize",20);ApiParamSupport.validatePagination(1,s);return s;}
    Boolean bool(String name){
        String raw=one(name);if(raw==null)return null;
        return switch(raw){case "true"->true;case "false"->false;default->throw ApiParamSupport.invalidField(name,"仅接受 true 或 false");};
    }
    <E extends Enum<E>> E enumeration(String name,Class<E> type){
        String raw=one(name);if(raw==null)return null;
        try{return Enum.valueOf(type,raw);}catch(IllegalArgumentException e){throw ApiParamSupport.invalidField(name,"无效枚举");}
    }
    BigDecimal amount(String name){String raw=one(name);return raw==null?null:money(raw,name);}
    static GameQueryDTO game(HttpServletRequest request){
        var q=new CatalogRequestParams(request,"keyword","categoryIds","tagIds","minPrice","maxPrice","discountOnly","freeOnly","page","pageSize","sortBy");
        BigDecimal min=q.amount("minPrice"),max=q.amount("maxPrice");
        if(min!=null&&max!=null&&min.compareTo(max)>0)throw ApiParamSupport.invalidField("maxPrice","最高价不得小于最低价");
        return new GameQueryDTO(q.keyword(),q.ids("categoryIds"),q.ids("tagIds"),min,max,Boolean.TRUE.equals(q.bool("discountOnly")),Boolean.TRUE.equals(q.bool("freeOnly")),q.page(),q.pageSize(),sort(q.one("sortBy"),"RELEASE_DATE","RELEASE_DATE","PRICE","SALES","NAME"));
    }
    static AdminGameQueryDTO adminGame(HttpServletRequest request){
        var q=new CatalogRequestParams(request,"keyword","status","categoryIds","tagIds","page","pageSize","sortBy");
        return new AdminGameQueryDTO(q.keyword(),q.enumeration("status",GameStatus.class),q.ids("categoryIds"),q.ids("tagIds"),q.page(),q.pageSize(),sort(q.one("sortBy"),"UPDATED_AT","CREATED_AT","UPDATED_AT","NAME","PRICE"));
    }
    static AdminTermQueryDTO adminTerm(HttpServletRequest request){
        var q=new CatalogRequestParams(request,"keyword","type","page","pageSize","sortBy");
        return new AdminTermQueryDTO(q.enumeration("type",TermType.class),q.keyword(),q.page(),q.pageSize(),sort(q.one("sortBy"),"SORT_ORDER","SORT_ORDER","NAME","CREATED_AT"));
    }
    static PromotionQueryDTO promotion(HttpServletRequest request){
        var q=new CatalogRequestParams(request,"gameId","keyword","enabled","phase","page","pageSize","sortBy");
        return new PromotionQueryDTO(ApiParamSupport.parseOptionalId(q.one("gameId"),"gameId"),q.keyword(),q.bool("enabled"),q.enumeration("phase",PromotionPhase.class),q.page(),q.pageSize(),sort(q.one("sortBy"),"START_AT","START_AT","END_AT","CREATED_AT"));
    }
}
