package com.arcadia.library;
import com.arcadia.library.mapper.GameEntitlementMapper;
import com.arcadia.library.service.impl.LibraryServiceImpl;
import com.arcadia.catalog.service.GameQueryService;
import com.arcadia.catalog.service.TaxonomyService;
import com.arcadia.common.exception.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
// AI 辅助生成（S4.3）：无权益时不得读取内部商品详情。
class LibraryServiceTest {
    @Test void rejectsNonOwnerBeforeLoadingGame(){
        var mapper=mock(GameEntitlementMapper.class);var games=mock(GameQueryService.class);
        var service=new LibraryServiceImpl(mapper,games,mock(TaxonomyService.class));
        assertEquals(ErrorCode.GAME_NOT_FOUND,assertThrows(BusinessException.class,()->service.detail(123L,456L)).errorCode());
        verifyNoInteractions(games);
    }
}
