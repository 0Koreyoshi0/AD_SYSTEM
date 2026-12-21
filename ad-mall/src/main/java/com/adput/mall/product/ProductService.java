package com.adput.mall.product;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.PageView;
import com.adput.common.exception.BizException;
import com.adput.mall.product.dto.ProductUpsertRequest;
import com.adput.mall.product.dto.ProductView;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 商品管理。商家只能操作自己的商品：所有写操作都带 merchant_id 条件，
 * 越权访问返回 40301（存在但不属于你）。
 */
@Service
public class ProductService {

    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;

    public ProductService(ProductMapper productMapper, CategoryMapper categoryMapper) {
        this.productMapper = productMapper;
        this.categoryMapper = categoryMapper;
    }

    public PageView<ProductView> listOwn(long merchantId, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        QueryWrapper<Product> wrapper = new QueryWrapper<>();
        wrapper.eq("merchant_id", merchantId).orderByAsc("id")
                .last("LIMIT " + safeSize + " OFFSET " + ((long) (safePage - 1) * safeSize));
        List<ProductView> views = productMapper.selectList(wrapper).stream().map(ProductService::toView).collect(Collectors.toList());
        long total = productMapper.selectCount(new QueryWrapper<Product>().eq("merchant_id", merchantId));
        return new PageView<>(views, total, safePage, safeSize);
    }

    public ProductView create(long merchantId, ProductUpsertRequest request) {
        validate(request);
        ensureNameAvailable(merchantId, request.name(), null);
        Product product = new Product();
        product.setMerchantId(merchantId);
        apply(product, request);
        productMapper.insert(product);
        return toView(product);
    }

    public ProductView update(long merchantId, long productId, ProductUpsertRequest request) {
        validate(request);
        Product product = requireOwned(merchantId, productId);
        ensureNameAvailable(merchantId, request.name(), productId);
        apply(product, request);
        productMapper.updateById(product);
        return toView(product);
    }

    public void delete(long merchantId, long productId) {
        Product product = requireOwned(merchantId, productId);
        productMapper.deleteById(product.getId());
    }

    public PageView<ProductView> listPublic(int page, int size) {
        return listPublic(page, size, null);
    }

    /**
     * 公开目录列表：可带关键字，按商品名或关键词模糊匹配（不区分大小写由 MySQL 排序规则决定）。
     * 关键字为空白时等同不过滤；列表与 total 用同一条件，避免分页与总数不一致。
     */
    public PageView<ProductView> listPublic(int page, int size, String keyword) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        String q = keyword == null ? "" : keyword.trim();
        long total = productMapper.selectCount(publicConditions(q));
        QueryWrapper<Product> wrapper = publicConditions(q);
        wrapper.orderByAsc("id")
                .last("LIMIT " + safeSize + " OFFSET " + ((long) (safePage - 1) * safeSize));
        List<ProductView> views = productMapper.selectList(wrapper).stream().map(ProductService::toView).collect(Collectors.toList());
        return new PageView<>(views, total, safePage, safeSize);
    }

    /** 公开列表的过滤条件：上架 + 可选关键字（name 或 keywords 模糊）。 */
    private static QueryWrapper<Product> publicConditions(String keyword) {
        QueryWrapper<Product> wrapper = new QueryWrapper<>();
        wrapper.eq("status", 1);
        if (!keyword.isEmpty()) {
            wrapper.and(w -> w.like("name", keyword).or().like("keywords", keyword));
        }
        return wrapper;
    }

    public ProductView getPublic(long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在或已下架");
        }
        return toView(product);
    }

    private Product requireOwned(long merchantId, long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
        if (product.getMerchantId() == null || product.getMerchantId() != merchantId) {
            throw new BizException(ErrorCode.NO_PERMISSION, "无权操作其他商家的商品");
        }
        return product;
    }

    private void ensureNameAvailable(long merchantId, String name, Long excludeId) {
        QueryWrapper<Product> wrapper = new QueryWrapper<>();
        wrapper.eq("merchant_id", merchantId).eq("name", name);
        if (excludeId != null) {
            wrapper.ne("id", excludeId);
        }
        if (productMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "商品名已存在：" + name);
        }
    }

    private void validate(ProductUpsertRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品名不能为空");
        }
        if (request.price() == null || request.price().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "价格必须大于 0");
        }
        if (request.categoryId() == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "categoryId 不能为空");
        }
        // 类目必须真实存在：否则商品会挂到不存在的类目上，广告定向与按类目聚合都会取不到数据
        if (categoryMapper.selectById(request.categoryId()) == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "类目不存在：" + request.categoryId());
        }
    }

    private void apply(Product product, ProductUpsertRequest request) {
        product.setName(request.name().trim());
        product.setCategoryId(request.categoryId());
        product.setKeywords(request.keywords());
        product.setPrice(request.price());
        product.setCoverUrl(request.coverUrl());
        product.setStatus(request.status() == null ? 1 : request.status());
    }

    private static ProductView toView(Product product) {
        return new ProductView(product.getId(), product.getName(), product.getCategoryId(), product.getKeywords(),
                product.getPrice(), product.getCoverUrl(), product.getStatus());
    }
}
