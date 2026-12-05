package com.arcadia.operation.service.impl;
import com.arcadia.operation.mapper.ActivityLogMapper;
import com.arcadia.operation.dto.ActivityLogQueryDTO;
import com.arcadia.operation.vo.ActivityLogVO;
import com.arcadia.operation.enums.ActivityType;
import com.arcadia.common.result.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.arcadia.operation.service.ActivityLogService;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import org.slf4j.*;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
// AI 辅助生成（S4.2）：登记失败不能返回成功详情。
@Service
public class ActivityLogServiceImpl implements ActivityLogService {
    private static final Logger log=LoggerFactory.getLogger(ActivityLogServiceImpl.class);
    private final ActivityLogMapper mapper;
    public ActivityLogServiceImpl(ActivityLogMapper mapper){this.mapper=mapper;}
    @Override public void recordView(Long userId,long gameId){
        try{if(mapper.insertView(userId,gameId,ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc()))!=1)
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);}
        catch(DataAccessException e){log.warn("VIEW insert failed gameId={} type={}",gameId,e.getClass().getSimpleName());throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);}
    }
    @Override @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void recordPurchase(long userId,long gameId,long orderItemId,java.time.LocalDateTime at){if(mapper.insertPurchase(userId,gameId,orderItemId,at)!=1)throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);}
    @Override @org.springframework.transaction.annotation.Transactional(readOnly=true)
    public PageResult<ActivityLogVO> list(ActivityLogQueryDTO q){
        var p=mapper.page(new Page<ActivityLogMapper.ActivityRow>(q.page(),q.pageSize()),q.userId(),q.gameId(),q.actionType()==null?null:q.actionType().code(),q.startAt(),q.endAt());
        return new PageResult<>(p.getRecords().stream().map(a->new ActivityLogVO(a.id().toString(),a.userId()==null?null:a.userId().toString(),a.username(),a.gameId().toString(),a.gameName(),ActivityType.fromCode(a.actionType()),a.orderNo(),ApiParamSupport.toInstant(a.createdAt()))).toList(),p.getTotal(),q.page(),q.pageSize(),p.getPages());
    }
}
