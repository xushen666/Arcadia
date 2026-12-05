package com.arcadia.catalog.service;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.vo.AdminGameDetailVO;
// AI 辅助生成（S4.2）。
public interface GameService {
    AdminGameDetailVO create(CreateGameDTO dto);
    AdminGameDetailVO update(long id,UpdateGameDTO dto);
    AdminGameDetailVO status(long id,UpdateGameStatusDTO dto);
    AdminGameDetailVO terms(long id,UpdateGameTermsDTO dto);
    void archive(long id);
}
