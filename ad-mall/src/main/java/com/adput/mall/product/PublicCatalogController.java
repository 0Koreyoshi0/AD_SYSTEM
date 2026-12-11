package com.adput.mall.product;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.PageView;
import com.adput.mall.product.dto.ProductView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 公开目录：类目、商品列表、商品详情（无需登录）。 */
@RestController
@RequestMapping("/api/public")
public class PublicCatalogController {

    private final ProductService productService;
    private final CategoryMapper categoryMapper;

    public PublicCatalogController(ProductService productService, CategoryMapper categoryMapper) {
        this.productService = productService;
        this.categoryMapper = categoryMapper;
    }

    @GetMapping("/category")
    public ApiResult<List<Category>> categories() {
        return ApiResult.ok(categoryMapper.selectList(null));
    }

    @GetMapping("/product")
    public ApiResult<PageView<ProductView>> products(@RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(productService.listPublic(page, size));
    }

    @GetMapping("/product/{id}")
    public ApiResult<ProductView> detail(@PathVariable long id) {
        return ApiResult.ok(productService.getPublic(id));
    }
}
