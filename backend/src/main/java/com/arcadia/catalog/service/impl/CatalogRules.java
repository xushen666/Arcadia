package com.arcadia.catalog.service.impl;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
// AI 辅助生成（S4.2）：目录共用输入规则，不允许客户端浮点金额或不规范 ID。
public final class CatalogRules {
    private CatalogRules() {}
    public static BusinessException error(ErrorCode code) { return new BusinessException(code); }
    public static String text(String value,String field,int max,int maxBytes,boolean required) {
        if(value==null) { if(required) throw ApiParamSupport.invalidField(field,"不能为空"); return null; }
        if(required) value=value.trim();
        if((required && value.isEmpty()) || value.codePointCount(0,value.length())>max
                || value.getBytes(StandardCharsets.UTF_8).length>maxBytes)
            throw ApiParamSupport.invalidField(field,"文本为空或超出长度限制");
        return value;
    }
    public static BigDecimal money(String raw,String field) {
        if(raw==null || !raw.matches("(0|[1-9][0-9]{0,9})\\.[0-9]{2}"))
            throw ApiParamSupport.invalidField(field,"金额必须为非负、两位小数字符串");
        return new BigDecimal(raw);
    }
    public static String money(BigDecimal value) { return value==null?null:value.setScale(2).toPlainString(); }
    public static LocalDate date(String raw,String field) {
        if(raw==null)return null;
        try { if(!raw.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new DateTimeException("format");
            LocalDate value=LocalDate.parse(raw); if(value.getYear()<1000)throw new DateTimeException("year"); return value; }
        catch(DateTimeException e){throw ApiParamSupport.invalidField(field,"无效日期");}
    }
    public static LocalDateTime time(String raw,String field) {
        if(raw==null)throw ApiParamSupport.invalidField(field,"不能为空");
        LocalDateTime value=ApiParamSupport.toUtcDateTime(ApiParamSupport.parseOptionalUtcInstant(raw,field));
        if(value.getYear()<1000 || value.getYear()>9999)throw ApiParamSupport.invalidField(field,"时间超出数据库范围");
        return value;
    }
    public static LocalDateTime now(){return ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());}
    public static List<Long> ids(List<String> raw,String field,int max,boolean required) {
        if(raw==null){if(required)throw ApiParamSupport.invalidField(field,"必须提供数组");return List.of();}
        if(raw.size()>max)throw ApiParamSupport.invalidField(field,"数组过长");
        List<Long> result=new ArrayList<>(); Set<Long> seen=new HashSet<>();
        for(String value:raw){long id=ApiParamSupport.parseId(value,field);
            if(!seen.add(id))throw error(ErrorCode.INVALID_TERM);result.add(id);}
        return result;
    }
    public static int nonNegative(Integer n,String field) {
        if(n==null || n<0)throw ApiParamSupport.invalidField(field,"必须为非负整数");
        return n;
    }
    public static Integer featured(Integer n) {
        if(n!=null && n<1)throw ApiParamSupport.invalidField("featuredSort","推荐顺序须为正整数");
        return n;
    }
    public static String sort(String raw,String fallback,String... allowed){
        if(raw==null)return fallback;
        if(!Set.of(allowed).contains(raw))throw ApiParamSupport.invalidField("sortBy","非法排序");
        return raw;
    }
}
