package com.adput.mall.behavior;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.UserType;
import com.adput.mall.auth.MallAuthInterceptor;
import com.adput.mall.auth.MallLoginUser;
import com.adput.mall.auth.RequireUserType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 消费者浏览行为采集。 */
@RestController
@RequestMapping("/api/mall/browse")
@RequireUserType(UserType.CONSUMER)
public class BrowseController {

    private final BrowseService browseService;

    public BrowseController(BrowseService browseService) {
        this.browseService = browseService;
    }

    @PostMapping
    public ApiResult<Long> record(HttpServletRequest request, @RequestBody BrowseRequest body) {
        MallLoginUser loginUser = (MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER);
        long id = browseService.record(loginUser, body.productId(), body.staySeconds() == null ? 0 : body.staySeconds());
        return ApiResult.ok(id);
    }

    /** 浏览上报请求体。 */
    public record BrowseRequest(Long productId, Integer staySeconds) {
    }
}
