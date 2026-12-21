package com.adput.platform.interest;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.BehaviorReportRequest;
import com.adput.common.dto.BehaviorReportResult;
import com.adput.common.dto.InterestTagDto;
import com.adput.common.dto.InterestView;
import com.adput.common.dto.InterestUpsertRequest;
import com.adput.common.exception.BizException;
import com.adput.platform.identity.mapper.UserProfileMapper;
import com.adput.platform.interest.mapper.BehaviorLogMapper;
import com.adput.platform.interest.mapper.UserInterestMapper;
import com.adput.platform.interest.model.BehaviorLog;
import com.adput.platform.interest.model.UserInterest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 兴趣档案：行为 → 标签权重。
 *
 * <p>α 取值：类目 1.0、关键词 0.8；停留超过 30 秒整体 ×1.5（长停留意味着真感兴趣）。</p>
 */
@Service
public class InterestService {

    private static final BigDecimal ALPHA_CATEGORY = new BigDecimal("25");
    private static final BigDecimal ALPHA_KEYWORD = new BigDecimal("25");
    private static final BigDecimal LONG_STAY_FACTOR = new BigDecimal("1.5");
    private static final int LONG_STAY_SECONDS = 30;
    private static final int TOP_TAGS = 50;
    private static final BigDecimal DEFAULT_ADMIN_WEIGHT = new BigDecimal("50");

    /** 会话有效期（分钟）：最近一次行为超过这个时长，就整体回落到长期画像。 */
    @org.springframework.beans.factory.annotation.Value("${adput.platform.recent-window-minutes:30}")
    private double recentWindowMinutes = 30d;

    private final BehaviorLogMapper behaviorLogMapper;
    private final UserInterestMapper userInterestMapper;
    private final UserProfileMapper userProfileMapper;

    public InterestService(BehaviorLogMapper behaviorLogMapper, UserInterestMapper userInterestMapper,
                           UserProfileMapper userProfileMapper) {
        this.behaviorLogMapper = behaviorLogMapper;
        this.userInterestMapper = userInterestMapper;
        this.userProfileMapper = userProfileMapper;
    }

    public BehaviorReportResult applyBehavior(BehaviorReportRequest request) {
        ensureUidKnown(request == null ? null : request.uid());
        LocalDateTime now = LocalDateTime.now();

        BehaviorLog log = new BehaviorLog();
        log.setUid(request.uid());
        log.setSourceSite(request.siteCode());
        log.setItemId(request.itemId());
        log.setItemName(request.itemName());
        log.setCategoryId(request.categoryId());
        log.setKeywords(request.keywords());
        log.setStaySeconds(request.staySeconds() == null ? 0 : request.staySeconds());
        log.setEventTime(request.eventTime() == null ? now : request.eventTime());
        behaviorLogMapper.insert(log);

        BigDecimal factor = isLongStay(request.staySeconds()) ? LONG_STAY_FACTOR : BigDecimal.ONE;
        List<String> changed = new ArrayList<>();
        // 类目标签优先用 categoryId：广告定向里存的是 ID，两边必须用同一把钥匙才能命中
        String categoryTagValue = notBlank(request.categoryId()) ? request.categoryId().trim() : request.categoryName();
        if (notBlank(categoryTagValue)) {
            changed.add(upsertTag(request.uid(), "CATEGORY", categoryTagValue.trim(),
                    ALPHA_CATEGORY.multiply(factor), now));
        }
        if (notBlank(request.keywords())) {
            for (String keyword : request.keywords().split("[,，;；]")) {
                String trimmed = keyword.trim();
                if (!trimmed.isEmpty()) {
                    changed.add(upsertTag(request.uid(), "KEYWORD", trimmed, ALPHA_KEYWORD.multiply(factor), now));
                }
            }
        }
        return new BehaviorReportResult(true, changed);
    }

    public InterestView tagsOf(String uid) {
        ensureUidKnown(uid);
        List<InterestTagDto> tags = userInterestMapper.selectTopByUid(uid, TOP_TAGS).stream()
                .map(row -> new InterestTagDto(row.getTagType(), row.getTagValue(), row.getWeight()))
                .collect(Collectors.toList());
        return new InterestView(uid, tags);
    }

    /**
     * 投放打分专用标签：在长期权重上叠加「最近意图放大」（会话意图优先）。
     *
     * <p>口径差异是刻意的：画像视图展示长期权重（可解释、变化慢），
     * 投放决策用放大后的有效权重（最近看过的类目立刻能参投）。
     * 放大只抬不压、会话过期自然回落，详见 {@link RecencyWeights}。</p>
     */
    public List<InterestTagDto> servingTags(String uid) {
        return servingTagsWithTime(uid).stream()
                .map(tag -> new InterestTagDto(tag.tagType(), tag.tagValue(), tag.weight()))
                .collect(Collectors.toList());
    }

    /**
     * 投放打分专用标签 + 各自最近活跃时间。
     *
     * <p>时间用于「最近看过的商品优先」排序：出价再高，只要是很久以前看的兴趣，
     * 也会排到刚看过的商品后面。</p>
     */
    public List<ServingTagDto> servingTagsWithTime(String uid) {
        ensureUidKnown(uid);
        LocalDateTime now = LocalDateTime.now();
        List<UserInterest> rows = userInterestMapper.selectTopByUid(uid, TOP_TAGS);
        LocalDateTime latest = latestActive(rows);
        return rows.stream()
                .map(row -> new ServingTagDto(row.getTagType(), row.getTagValue(),
                        BigDecimal.valueOf(RecencyWeights.amplify(
                                        row.getWeight() == null ? 0d : row.getWeight().doubleValue(),
                                        row.getLastActiveAt(), latest, now, recentWindowMinutes))
                                .setScale(2, java.math.RoundingMode.HALF_UP),
                        row.getLastActiveAt()))
                .collect(Collectors.toList());
    }

    /**
     * 会话标签：只含「最近一次行为上报」带出来的标签（权重取峰值）。
     *
     * <p>投放按它做相关性分层的第一层——会话层压过长期层与出价；
     * 会话过期后返回空列表，投放自动回落到长期画像。</p>
     */
    public List<InterestTagDto> sessionTags(String uid) {
        return sessionTagsWithTime(uid).stream()
                .map(tag -> new InterestTagDto(tag.tagType(), tag.tagValue(), tag.weight()))
                .collect(Collectors.toList());
    }

    /** 会话标签 + 活跃时间（同一次上报的标签共用一个时间）。 */
    public List<ServingTagDto> sessionTagsWithTime(String uid) {
        ensureUidKnown(uid);
        LocalDateTime now = LocalDateTime.now();
        List<UserInterest> rows = userInterestMapper.selectTopByUid(uid, TOP_TAGS);
        LocalDateTime latest = latestActive(rows);
        return rows.stream()
                .filter(row -> RecencyWeights.inBurst(row.getLastActiveAt(), latest, now, recentWindowMinutes))
                .map(row -> new ServingTagDto(row.getTagType(), row.getTagValue(),
                        BigDecimal.valueOf(RecencyWeights.PEAK).setScale(2, java.math.RoundingMode.HALF_UP),
                        row.getLastActiveAt()))
                .collect(Collectors.toList());
    }

    private static LocalDateTime latestActive(List<UserInterest> rows) {
        return rows.stream()
                .map(UserInterest::getLastActiveAt)
                .filter(at -> at != null)
                .max(LocalDateTime::compareTo)
                .orElse(null);
    }

    /** 管理员维护：UPSERT 直接设定权重，DELETE 移除标签。 */
    public InterestView maintain(String uid, InterestUpsertRequest request) {
        ensureUidKnown(uid);
        if (request == null || isBlank(request.op())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "op 不能为空（UPSERT / DELETE）");
        }
        String op = request.op().trim().toUpperCase();
        if (isBlank(request.tagType()) || isBlank(request.tagValue())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "tagType 与 tagValue 不能为空");
        }
        String tagType = request.tagType().trim().toUpperCase();
        String tagValue = request.tagValue().trim();
        if ("DELETE".equals(op)) {
            userInterestMapper.deleteByUidTag(uid, tagType, tagValue);
            return tagsOf(uid);
        }
        if (!"UPSERT".equals(op)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "op 只能是 UPSERT 或 DELETE");
        }
        BigDecimal weight = request.weight() == null ? DEFAULT_ADMIN_WEIGHT : request.weight();
        userInterestMapper.upsert(uid, tagType, tagValue, weight.setScale(2, java.math.RoundingMode.HALF_UP), LocalDateTime.now());
        return tagsOf(uid);
    }

    private String upsertTag(String uid, String tagType, String tagValue, BigDecimal alpha, LocalDateTime now) {
        UserInterest existing = userInterestMapper.selectByUidTag(uid, tagType, tagValue);
        BigDecimal newWeight = InterestWeightCalculator.calc(
                existing == null ? null : existing.getWeight(),
                existing == null ? null : existing.getLastActiveAt(),
                now, alpha);
        userInterestMapper.upsert(uid, tagType, tagValue, newWeight, now);
        return tagType + ":" + tagValue;
    }

    private void ensureUidKnown(String uid) {
        if (isBlank(uid)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "uid 不能为空");
        }
        if (userProfileMapper.selectByUid(uid) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "UID 不存在：" + uid);
        }
    }

    private static boolean isLongStay(Integer staySeconds) {
        return staySeconds != null && staySeconds > LONG_STAY_SECONDS;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** 逗号/中文逗号/分号切分关键词，供上层复用。 */
    public static List<String> splitKeywords(String keywords) {
        if (keywords == null || keywords.isBlank()) {
            return List.of();
        }
        return Arrays.stream(keywords.split("[,，;；]")).map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
