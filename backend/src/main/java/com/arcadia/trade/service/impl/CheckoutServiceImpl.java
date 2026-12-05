package com.arcadia.trade.service.impl;
// AI 辅助生成（S4.4）。
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.LongPredicate;
import com.arcadia.trade.vo.*;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
import com.arcadia.trade.service.CheckoutService;
import com.arcadia.catalog.service.GamePriceService;
import com.arcadia.catalog.service.GamePriceService.SaleQuote;
import com.arcadia.catalog.entity.Game;
import com.arcadia.catalog.enums.GameStatus;
import com.arcadia.library.service.LibraryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class CheckoutServiceImpl implements CheckoutService {
    private static final BigDecimal MAX = new BigDecimal("9999999999.99");
    private final GamePriceService prices;
    private final LibraryService library;

    public CheckoutServiceImpl(GamePriceService prices, LibraryService library) {
        this.prices = prices;
        this.library = library;
    }

    private void check(List<Long> requested, LongPredicate onSale, LongPredicate owned) {
        List<PurchaseConflictVO> conflicts = new ArrayList<>();
        for (long id : requested) {
            String reason = !onSale.test(id) ? "GAME_UNAVAILABLE" : owned.test(id) ? "GAME_ALREADY_OWNED" : null;
            if (reason != null) conflicts.add(new PurchaseConflictVO(Long.toString(id), reason));
        }
        if (!conflicts.isEmpty()) {
            ErrorCode code = conflicts.stream().anyMatch(c -> c.reason().equals("GAME_UNAVAILABLE"))
                ? ErrorCode.GAME_UNAVAILABLE : ErrorCode.GAME_ALREADY_OWNED;
            throw new BusinessException(code, new PurchaseConflictsVO(conflicts));
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void checkLocked(long userId, List<Game> games, List<Long> requested) {
        Set<Long> onSale = new HashSet<>();
        for (Game game : games) {
            if (game != null && game.getStatus() == GameStatus.ON_SALE.code()) onSale.add(game.getId());
        }
        check(requested, onSale::contains, id -> library.ownedLocked(userId, id));
    }

    private List<Long> sortedIds(List<Long> ids) {
        if (ids.isEmpty() || ids.size() > 50 || new HashSet<>(ids).size() != ids.size()) {
            throw error(ErrorCode.INVALID_PARAMETER);
        }
        return ids.stream().sorted().toList();
    }

    @Override
    @Transactional(readOnly = true)
    public QuoteVO quote(long userId, List<Long> ids) {
        List<Long> sorted = sortedIds(ids);
        LocalDateTime at = now();
        Map<Long, SaleQuote> quotes = new LinkedHashMap<>();
        for (long id : sorted) {
            SaleQuote quote = prices.quoteForOnSale(id, at);
            if (quote != null) quotes.put(id, quote);
        }
        check(sorted, quotes::containsKey, id -> library.owned(userId, id));
        return summarize(quotes);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public QuoteVO lockedQuote(long userId, List<Long> ids) {
        List<Long> sorted = sortedIds(ids);
        List<Game> games = new ArrayList<>();
        for (long id : sorted) games.add(prices.lockGameOrNull(id));
        checkLocked(userId, games, sorted);
        LocalDateTime at = now();
        Map<Long, SaleQuote> quotes = new LinkedHashMap<>();
        for (Game game : games) {
            var promotion = prices.lockPromotions(game.getId()).stream()
                .filter(p -> p.getEnabled() == 1 && !at.isBefore(p.getStartAt()) && at.isBefore(p.getEndAt()))
                .findFirst().orElse(null);
            quotes.put(game.getId(), new SaleQuote(game.getName(), game.getOriginalPrice(), prices.current(game, promotion)));
        }
        return summarize(quotes);
    }

    private QuoteVO summarize(Map<Long, SaleQuote> quotes) {
        BigDecimal original = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        List<QuoteItemVO> items = new ArrayList<>();
        for (var entry : quotes.entrySet()) {
            SaleQuote quote = entry.getValue();
            original = original.add(quote.originalPrice());
            total = total.add(quote.finalPrice());
            items.add(new QuoteItemVO(entry.getKey().toString(), quote.name(), money(quote.originalPrice()), money(quote.finalPrice())));
        }
        if (total.compareTo(MAX) > 0) throw ApiParamSupport.invalidField("gameIds", "订单总价超限，请减少购买项");
        return new QuoteVO(items, money(original), money(original.subtract(total)), money(total));
    }
}
