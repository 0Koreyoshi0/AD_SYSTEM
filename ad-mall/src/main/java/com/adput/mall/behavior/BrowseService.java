package com.adput.mall.behavior;

import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.adput.mall.auth.MallLoginUser;
import com.adput.mall.product.Category;
import com.adput.mall.product.CategoryMapper;
import com.adput.mall.product.Product;
import com.adput.mall.product.ProductMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/** 浏览采集：先落本地库（reported=0），再异步上报平台。 */
@Service
public class BrowseService {

    private final BrowseLogMapper browseLogMapper;
    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final BehaviorReporter behaviorReporter;

    public BrowseService(BrowseLogMapper browseLogMapper, ProductMapper productMapper,
                         CategoryMapper categoryMapper, BehaviorReporter behaviorReporter) {
        this.browseLogMapper = browseLogMapper;
        this.productMapper = productMapper;
        this.categoryMapper = categoryMapper;
        this.behaviorReporter = behaviorReporter;
    }

    public long record(MallLoginUser loginUser, long productId, int staySeconds) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
        BrowseLog browseLog = new BrowseLog();
        browseLog.setConsumerId(loginUser.userId());
        browseLog.setPlatformUid(loginUser.uid());
        browseLog.setProductId(productId);
        browseLog.setCategoryId(product.getCategoryId());
        browseLog.setKeywords(product.getKeywords());
        browseLog.setStaySeconds(Math.max(staySeconds, 0));
        browseLog.setReported(0);
        browseLog.setRetryCount(0);
        browseLog.setCreatedAt(LocalDateTime.now());
        browseLogMapper.insert(browseLog);

        behaviorReporter.reportAsync(browseLog, categoryNameOf(product.getCategoryId()));
        return browseLog.getId();
    }

    private String categoryNameOf(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        Category category = categoryMapper.selectById(categoryId);
        return category == null ? null : category.getName();
    }
}
