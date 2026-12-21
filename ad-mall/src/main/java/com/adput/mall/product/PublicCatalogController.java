package com.adput.mall.product;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.UserType;
import com.adput.common.dto.PageView;
import com.adput.common.exception.BizException;
import com.adput.mall.auth.MallJwtService;
import com.adput.mall.auth.MallLoginUser;
import com.adput.mall.behavior.BrowseService;
import com.adput.mall.product.dto.ProductView;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 公开目录：类目、商品列表、商品详情（无需登录；登录用户浏览会触发行为采集）。 */
@RestController
@RequestMapping("/api/public")
public class PublicCatalogController {

    private static final Logger log = LoggerFactory.getLogger(PublicCatalogController.class);
    private static final String BEARER = "Bearer ";

    private final ProductService productService;
    private final CategoryMapper categoryMapper;
    private final BrowseService browseService;
    private final MallJwtService mallJwtService;

    public PublicCatalogController(ProductService productService, CategoryMapper categoryMapper,
                                   BrowseService browseService, MallJwtService mallJwtService) {
        this.productService = productService;
        this.categoryMapper = categoryMapper;
        this.browseService = browseService;
        this.mallJwtService = mallJwtService;
    }

    @GetMapping("/category")
    public ApiResult<List<Category>> categories() {
        return ApiResult.ok(categoryMapper.selectList(null));
    }

    @GetMapping("/product")
    public ApiResult<PageView<ProductView>> products(@RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size,
                                                     @RequestParam(required = false) String q) {
        return ApiResult.ok(productService.listPublic(page, size, q));
    }

    @GetMapping("/product/{id}")
    public ApiResult<ProductView> detail(@PathVariable long id, HttpServletRequest request) {
        ProductView view = productService.getPublic(id);
        recordBrowseIfLoggedIn(request, id);
        return ApiResult.ok(view);
    }

    /** 埋点绝不影响详情页：任何异常只记日志。 */
    private void recordBrowseIfLoggedIn(HttpServletRequest request, long productId) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            return;
        }
        try {
            MallLoginUser loginUser = mallJwtService.parse(header.substring(BEARER.length()).trim());
            if (loginUser.userType() == UserType.CONSUMER) {
                browseService.record(loginUser, productId, 0);
            }
        } catch (BizException e) {
            log.debug("详情页埋点忽略：{}", e.getMessage());
        } catch (RuntimeException e) {
            log.warn("详情页埋点异常已忽略：{}", e.toString());
        }
    }
}
