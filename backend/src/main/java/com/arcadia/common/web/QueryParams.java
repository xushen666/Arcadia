package com.arcadia.common.web;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import jakarta.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;
import com.arcadia.common.exception.*;
import static com.arcadia.common.web.ApiParamSupport.*;
public final class QueryParams {
    private final HttpServletRequest request;
    public QueryParams(HttpServletRequest request,String... allowed){
        this.request=request;assertNoRequestBody(request);
        if(!Set.of(allowed).containsAll(request.getParameterMap().keySet()))throw new BusinessException(ErrorCode.INVALID_PARAMETER);
    }
    public String one(String key){String[] v=request.getParameterValues(key);if(v==null)return null;if(v.length!=1)throw invalidField(key,"不允许重复参数");return v[0];}
    public int integer(String key,int fallback,int min,int max){String raw=one(key);if(raw==null)return fallback;try{if(!raw.matches("[0-9]+"))throw new NumberFormatException();int v=Integer.parseInt(raw);if(v<min||v>max)throw new NumberFormatException();return v;}catch(NumberFormatException ex){throw invalidField(key,"整数超出范围");}}
    public int page(){return integer("page",1,1,10000);}
    public int size(){return integer("pageSize",20,1,100);}
    public String keyword(){return normalizeOptionalKeyword(one("keyword"));}
    public Long id(String key){return parseOptionalId(one(key),key);}
    public <E extends Enum<E>> E enumeration(String key,Class<E> type){String v=one(key);if(v==null)return null;try{return Enum.valueOf(type,v);}catch(IllegalArgumentException e){throw invalidField(key,"非法枚举");}}
    public String sort(String fallback,String... allowed){String v=one("sortBy");if(v==null)return fallback;if(!Set.of(allowed).contains(v))throw invalidField("sortBy","非法排序");return v;}
    public LocalDateTime time(String key){return toUtcDateTime(parseOptionalUtcInstant(one(key),key));}
    public void range(LocalDateTime start,LocalDateTime end){if(start!=null&&end!=null&&!start.isBefore(end))throw invalidField("endAt","结束时间必须晚于开始时间");}
    public List<Long> ids(String key,int max,boolean required){String[] v=request.getParameterValues(key);return ids(v==null?null:Arrays.asList(v),key,max,required);}
    public static List<Long> ids(List<String> raw,String key,int max,boolean required){
        if(raw==null){if(required)throw invalidField(key,"必须提供数组");return List.of();}
        if(raw.size()>max||(required&&raw.isEmpty()))throw invalidField(key,"数组长度超出范围");
        Set<Long> values=new LinkedHashSet<>();for(String v:raw)if(!values.add(parseId(v,key)))throw invalidField(key,"ID 不得重复");
        return List.copyOf(values);
    }
}
