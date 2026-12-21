package com.adput.news.article;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.dto.PageView;
import com.adput.common.exception.BizException;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 新闻列表与详情。 */
@RestController
@RequestMapping("/api/news")
public class ArticleController {

    private final ArticleMapper articleMapper;

    public ArticleController(ArticleMapper articleMapper) {
        this.articleMapper = articleMapper;
    }

    @GetMapping("/list")
    public ApiResult<PageView<Article>> list(@RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "10") int size,
                                             @RequestParam(required = false) String q) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        String keyword = q == null ? "" : q.trim();
        long total = articleMapper.selectCount(articleConditions(keyword));
        QueryWrapper<Article> wrapper = articleConditions(keyword);
        wrapper.orderByDesc("published_at", "id")
                .last("LIMIT " + safeSize + " OFFSET " + ((long) (safePage - 1) * safeSize));
        List<Article> records = articleMapper.selectList(wrapper);
        return ApiResult.ok(new PageView<>(records, total, safePage, safeSize));
    }

    /** 列表过滤条件：可选关键字，按标题或摘要模糊匹配。 */
    private static QueryWrapper<Article> articleConditions(String keyword) {
        QueryWrapper<Article> wrapper = new QueryWrapper<>();
        if (!keyword.isEmpty()) {
            wrapper.and(w -> w.like("title", keyword).or().like("summary", keyword));
        }
        return wrapper;
    }

    @GetMapping("/{id}")
    public ApiResult<Article> detail(@PathVariable long id) {
        Article article = articleMapper.selectById(id);
        if (article == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        return ApiResult.ok(article);
    }
}
