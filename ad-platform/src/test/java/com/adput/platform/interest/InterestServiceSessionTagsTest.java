package com.adput.platform.interest;

import com.adput.common.dto.BehaviorReportRequest;
import com.adput.common.dto.InterestTagDto;
import com.adput.platform.identity.mapper.UserProfileMapper;
import com.adput.platform.identity.model.UserProfile;
import com.adput.platform.interest.mapper.UserInterestMapper;
import com.adput.platform.interest.model.UserInterest;
import com.adput.platform.support.AdDbTestSupport;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 会话标签：只挑出「最近一次行为上报」带来的标签，供投放做相关性分层。
 *
 * <p>长期画像里的旧标签不进会话层——否则「看着像最近意图」的旧标签会把会话层撑满，
 * 分层就退化成原来的按分数排序。</p>
 *
 * <p><b>用独立测试 UID</b>：以前直接拿 U100001 做用例，那个 UID 可能是真实演示账号，
 * 用例里的 upsert 会把真实用户的兴趣权重/活跃时间改掉；现在用专用 UID，跑完由
 * {@link AdDbTestSupport} 按 id 清理，绝不碰真实画像。</p>
 */
@Tag("db")
@SpringBootTest
class InterestServiceSessionTagsTest extends AdDbTestSupport {

    private static final String UID = "U_SESSION_TAGS_TEST";

    @Autowired
    private UserInterestMapper userInterestMapper;

    @Autowired
    private UserProfileMapper userProfileMapper;

    @Autowired
    private InterestService interestService;

    /** 投放/行为上报都要求 UID 已建档，这里为专用测试 UID 建一条（跑完按 id 清理）。 */
    private void ensureProfile() {
        if (userProfileMapper.selectByUid(UID) != null) {
            return;
        }
        UserProfile profile = new UserProfile();
        profile.setUid(UID);
        profile.setNickname("会话标签测试");
        profile.setSourceSite("news");
        profile.setLocalUserId("test-session-tags");
        profile.setCreatedAt(LocalDateTime.now());
        userProfileMapper.insert(profile);
    }

    private void clearInterests() {
        for (UserInterest row : userInterestMapper.selectTopByUid(UID, 100)) {
            userInterestMapper.deleteByUidTag(UID, row.getTagType(), row.getTagValue());
        }
    }

    @Test
    void sessionTags_只含最近一次上报的标签_较旧标签不进会话层() {
        ensureProfile();
        clearInterests();
        // 长期画像里已有一条更早的标签（会话有效期之外）
        userInterestMapper.upsert(UID, "CATEGORY", "4", new BigDecimal("100"), LocalDateTime.now().minusMinutes(40));
        userInterestMapper.upsert(UID, "CATEGORY", "9", new BigDecimal("100"), LocalDateTime.now().minusMinutes(40));
        assertTrue(interestService.sessionTags(UID).isEmpty(), "会话已过期时应没有会话标签");

        interestService.applyBehavior(new BehaviorReportRequest("news", UID, "6", "全棉四件套",
                "9", "家纺", "纯棉,家纺,四件套", 45, null));

        List<InterestTagDto> session = interestService.sessionTags(UID);
        assertTrue(session.stream().anyMatch(t -> "CATEGORY".equals(t.tagType()) && "9".equals(t.tagValue())),
                "最近一次上报的类目应进会话层：" + session);
        assertFalse(session.stream().anyMatch(t -> "CATEGORY".equals(t.tagType()) && "4".equals(t.tagValue())),
                "更早的长期标签不应进会话层：" + session);
        for (InterestTagDto tag : session) {
            assertEquals(100d, tag.weight().doubleValue(), 0.01, "会话标签权重应为峰值：" + tag);
        }
        clearInterests();
    }
}
