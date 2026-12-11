package com.adput.platform.interest;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.InterestUpsertRequest;
import com.adput.common.dto.InterestView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-04/05：兴趣档案读取与管理员维护。 */
@RestController
@RequestMapping("/openapi/interest")
public class InterestController {

    private final InterestService interestService;

    public InterestController(InterestService interestService) {
        this.interestService = interestService;
    }

    @GetMapping("/{uid}")
    public ApiResult<InterestView> tags(@PathVariable String uid) {
        return ApiResult.ok(interestService.tagsOf(uid));
    }

    @PutMapping("/{uid}")
    public ApiResult<InterestView> maintain(@PathVariable String uid, @RequestBody InterestUpsertRequest request) {
        return ApiResult.ok(interestService.maintain(uid, request));
    }
}
