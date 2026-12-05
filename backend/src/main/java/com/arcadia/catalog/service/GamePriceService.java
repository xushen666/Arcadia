package com.arcadia.catalog.service;
import com.arcadia.catalog.entity.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
// AI 辅助生成（S4.2）：后续交易只可在自己的事务中使用权威锁定读。
public interface GamePriceService {
    record SaleQuote(String name, BigDecimal originalPrice, BigDecimal finalPrice) {}

    SaleQuote quoteForOnSale(long gameId, LocalDateTime at);
    boolean isOnSale(long gameId);
    Game lockGame(long gameId);
    Game lockGameOrNull(long gameId);
    Promotion active(Game game, LocalDateTime now);
    BigDecimal current(Game game, Promotion promotion);
    int discount(BigDecimal original, BigDecimal current);
    List<Promotion> lockPromotions(long gameId);
    void validateOriginalPrice(long gameId, BigDecimal proposed, LocalDateTime now);
    LocalDateTime nextBoundary(Long gameId, LocalDateTime now);
}
