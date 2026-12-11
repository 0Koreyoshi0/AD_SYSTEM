package com.adput.mall.product;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.UserType;
import com.adput.common.dto.PageView;
import com.adput.mall.auth.MallAuthInterceptor;
import com.adput.mall.auth.MallLoginUser;
import com.adput.mall.auth.RequireUserType;
import com.adput.mall.product.dto.ProductUpsertRequest;
import com.adput.mall.product.dto.ProductView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 商家商品管理（/api/mall/product）。 */
@RestController
@RequestMapping("/api/mall/product")
@RequireUserType(UserType.MERCHANT)
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ApiResult<PageView<ProductView>> list(HttpServletRequest request,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size) {
        MallLoginUser loginUser = (MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER);
        return ApiResult.ok(productService.listOwn(loginUser.userId(), page, size));
    }

    @PostMapping
    public ApiResult<ProductView> create(HttpServletRequest request, @RequestBody ProductUpsertRequest body) {
        MallLoginUser loginUser = (MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER);
        return ApiResult.ok(productService.create(loginUser.userId(), body));
    }

    @PutMapping("/{id}")
    public ApiResult<ProductView> update(HttpServletRequest request, @PathVariable long id,
                                         @RequestBody ProductUpsertRequest body) {
        MallLoginUser loginUser = (MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER);
        return ApiResult.ok(productService.update(loginUser.userId(), id, body));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(HttpServletRequest request, @PathVariable long id) {
        MallLoginUser loginUser = (MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER);
        productService.delete(loginUser.userId(), id);
        return ApiResult.ok();
    }
}
