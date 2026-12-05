package com.arcadia.catalog;

import com.arcadia.catalog.entity.Game;
import com.arcadia.catalog.entity.Promotion;
import com.arcadia.catalog.enums.GameStatus;
import com.arcadia.catalog.mapper.GameMapper;
import com.arcadia.catalog.mapper.PromotionMapper;
import com.arcadia.catalog.service.impl.CatalogRules;
import com.arcadia.catalog.service.impl.GamePriceServiceImpl;
import com.arcadia.common.exception.BusinessException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

// AI 辅助生成（S4.2）：固定金额、零元、折扣向下取整与非在售语义。
class GamePriceServiceTest {
    private final GamePriceServiceImpl service=new GamePriceServiceImpl(mock(GameMapper.class),mock(PromotionMapper.class));

    @Test void moneyAndDiscountAreExact(){
        assertEquals(new BigDecimal("9999999999.99"),CatalogRules.money("9999999999.99","price"));
        for(String invalid: new String[]{"1","1.0","-1.00","01.00","1e2","10000000000.00","1.001"})
            assertThrows(BusinessException.class,()->CatalogRules.money(invalid,"price"));
        assertEquals(33,service.discount(new BigDecimal("3.00"),new BigDecimal("2.00")));
        assertEquals(100,service.discount(new BigDecimal("10.00"),new BigDecimal("0.00")));
        assertEquals(0,service.discount(BigDecimal.ZERO,BigDecimal.ZERO));
    }

    @Test void currentPriceDependsOnSaleState(){
        Game g=new Game();g.setOriginalPrice(new BigDecimal("100.00"));g.setStatus(GameStatus.ON_SALE.code());
        Promotion p=new Promotion();p.setSalePrice(new BigDecimal("49.99"));
        assertEquals(new BigDecimal("100.00"),service.current(g,null));
        assertEquals(new BigDecimal("49.99"),service.current(g,p));
        g.setStatus(GameStatus.OFF_SALE.code());assertNull(service.current(g,p));
    }
}
