package com.arcadia.trade.controller;
import com.arcadia.trade.service.*;
import com.arcadia.trade.dto.*;
import com.arcadia.trade.vo.*;
import com.arcadia.trade.enums.*;
import com.arcadia.common.result.*;
import com.arcadia.common.web.*;
import com.arcadia.user.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.util.*;
import static com.arcadia.common.web.ApiParamSupport.*;
// AI 辅助生成（S4.4）。
@RestController @RequestMapping("/api/v1/me/game-states") public class GameStateController {
    private final GameStateService states;public GameStateController(GameStateService states){this.states=states;}
    @GetMapping public Result<List<GameStateVO>> list(HttpServletRequest r){var q=new QueryParams(r,"gameIds");return Result.success(states.states(AuthenticatedUser.requireCurrent().id(),q.ids("gameIds",100,true)));}
}
