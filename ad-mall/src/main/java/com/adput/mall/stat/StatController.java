package com.adput.mall.stat;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.UserType;
import com.adput.mall.ad.AdRef;
import com.adput.mall.ad.MallAdService;
import com.adput.mall.auth.MallAuthInterceptor;
import com.adput.mall.auth.MallLoginUser;
import com.adput.mall.auth.RequireUserType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 效果看板：只允许看自己广告的统计。 */
@RestController
@RequestMapping("/api/mall/ad")
@RequireUserType(UserType.MERCHANT)
public class StatController {

    private final MallAdService mallAdService;
    private final PlatformStatClient platformStatClient;

    public StatController(MallAdService mallAdService, PlatformStatClient platformStatClient) {
        this.mallAdService = mallAdService;
        this.platformStatClient = platformStatClient;
    }

    @GetMapping("/{id}/stat")
    public ApiResult<Object> stat(HttpServletRequest request, @PathVariable long id,
                                  @RequestParam(required = false) String from,
                                  @RequestParam(required = false) String to) {
        MallLoginUser loginUser = (MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER);
        AdRef ref = mallAdService.requireOwned(loginUser, id);
        return ApiResult.ok(platformStatClient.stat(ref.getPlatformAdId(), from, to));
    }
}
