package com.campusoverflow.identity.interfaces;

import com.campusoverflow.identity.application.UserHandleView;
import com.campusoverflow.identity.application.UserQueryService;
import com.campusoverflow.shared.security.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 用户检索接口：供编辑器内 @昵称补全，仅返回登录可见的轻量句柄。 */
@Tag(name = "用户 User")
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserQueryService users;

    public UserController(UserQueryService users) {
        this.users = users;
    }

    @Operation(summary = "按昵称/学号模糊匹配（@提及补全）")
    @GetMapping("/autocomplete")
    public List<UserHandleView> autocomplete(@Parameter(hidden = true) Actor actor,
                                             @RequestParam(defaultValue = "") String q,
                                             @RequestParam(defaultValue = "10") int limit) {
        return users.autocomplete(q, limit);
    }
}
