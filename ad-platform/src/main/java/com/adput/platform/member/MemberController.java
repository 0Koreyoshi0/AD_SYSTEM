package com.adput.platform.member;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.Role;
import com.adput.common.dto.MemberRegisterRequest;
import com.adput.common.dto.MemberRegisterResponse;
import com.adput.common.dto.PageView;
import com.adput.platform.auth.RequireRole;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 会员管理（仅 ADMIN）。 */
@RestController
@RequestMapping("/api/member")
@RequireRole(Role.ADMIN)
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @PostMapping("/register")
    public ApiResult<MemberRegisterResponse> register(@RequestBody MemberRegisterRequest request) {
        return ApiResult.ok(memberService.register(request));
    }

    @GetMapping("/page")
    public ApiResult<PageView<MemberView>> page(@RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(memberService.page(page, size));
    }
}
