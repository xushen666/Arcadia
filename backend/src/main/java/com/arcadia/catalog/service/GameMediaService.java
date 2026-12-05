package com.arcadia.catalog.service;
import com.arcadia.catalog.enums.MediaType;
import com.arcadia.catalog.vo.MediaVO;
import com.arcadia.catalog.dto.UpdateMediaOrderDTO;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;
// AI 辅助生成（S4.2）。
public interface GameMediaService {
    MediaVO create(long gameId,MediaType type,int sortOrder,MultipartFile file);
    MediaVO replace(long gameId,long mediaId,MultipartFile file);
    List<MediaVO> reorder(long gameId,UpdateMediaOrderDTO dto);
    void delete(long gameId,long mediaId);
}
