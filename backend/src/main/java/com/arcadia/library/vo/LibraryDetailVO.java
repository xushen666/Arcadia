package com.arcadia.library.vo;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import com.arcadia.catalog.vo.*;
import java.time.*;
import java.util.List;
public record LibraryDetailVO(RelatedGameVO game,Instant acquiredAt,String shortDescription,String description,String developer,String publisher,LocalDate releaseDate,String heroUrl,List<MediaVO> screenshots,List<TermVO> categories,List<TermVO> tags,String platforms,String languages,String minimumRequirements,String recommendedRequirements) {}
