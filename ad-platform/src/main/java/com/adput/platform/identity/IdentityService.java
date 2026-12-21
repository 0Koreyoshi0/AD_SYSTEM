package com.adput.platform.identity;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.IdentityIssueResponse;
import com.adput.common.dto.IdentityVerifyResponse;
import com.adput.common.exception.BizException;
import com.adput.platform.identity.mapper.UserProfileMapper;
import com.adput.platform.identity.model.UserProfile;
import com.adput.platform.interest.mapper.UserInterestMapper;
import com.adput.platform.interest.model.UserInterest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 全局身份：同一 (siteCode, localUserId) 永远得到同一 UID。
 *
 * <p>UID 形如 {@code U100001}，取自 user_profile 自增主键推导；并发下靠
 * (source_site, local_user_id) 唯一键兜底，冲突时回查已有档案。</p>
 */
@Service
public class IdentityService {

    private static final int MAX_UID_ATTEMPTS = 3;
    private static final long UID_BASE = 100000L;

    private final UserProfileMapper userProfileMapper;
    private final TicketService ticketService;
    private final UserInterestMapper userInterestMapper;

    public IdentityService(UserProfileMapper userProfileMapper, TicketService ticketService,
                           UserInterestMapper userInterestMapper) {
        this.userProfileMapper = userProfileMapper;
        this.ticketService = ticketService;
        this.userInterestMapper = userInterestMapper;
    }

    public IdentityIssueResponse issue(String siteCode, String localUserId, String localUserName) {
        UserProfile profile = userProfileMapper.selectBySiteAndLocal(siteCode, localUserId);
        if (profile == null) {
            profile = createProfile(siteCode, localUserId, localUserName);
        }
        long expireAt = System.currentTimeMillis() + ticketService.ttlMillis();
        return new IdentityIssueResponse(profile.getUid(), ticketService.sign(profile.getUid(), expireAt), expireAt);
    }

    public IdentityVerifyResponse verify(String uid) {
        if (uid == null || uid.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "uid 不能为空");
        }
        UserProfile profile = userProfileMapper.selectByUid(uid.trim());
        return new IdentityVerifyResponse(profile != null, uid.trim(), profile == null ? null : profile.getNickname());
    }

    /**
     * 跨站账号绑定：把媒体站旧 UID 的画像合并进电商 UID。
     * 只合并 user_interest（同标签权重取大、活跃时间取新），合并后清空旧 UID 的兴趣。
     * 档案与行为日志不动（它们只做来源追溯，可保留两份）。
     */
    public IdentityMergeResponse merge(String fromUid, String toUid) {
        if (fromUid == null || fromUid.isBlank() || toUid == null || toUid.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "fromUid 与 toUid 不能为空");
        }
        String from = fromUid.trim();
        String to = toUid.trim();
        if (from.equals(to)) {
            return new IdentityMergeResponse(false, from, to);
        }
        List<UserInterest> source = userInterestMapper.selectTopByUid(from, 1000);
        if (source.isEmpty()) {
            return new IdentityMergeResponse(false, from, to);
        }
        for (UserInterest tag : source) {
            UserInterest existing = userInterestMapper.selectByUidTag(to, tag.getTagType(), tag.getTagValue());
            BigDecimal weight = tag.getWeight() == null ? BigDecimal.ZERO : tag.getWeight();
            if (existing != null && existing.getWeight() != null && existing.getWeight().compareTo(weight) > 0) {
                weight = existing.getWeight();
            }
            LocalDateTime activeAt = tag.getLastActiveAt() == null ? LocalDateTime.now() : tag.getLastActiveAt();
            if (existing != null && existing.getLastActiveAt() != null
                    && existing.getLastActiveAt().isAfter(activeAt)) {
                activeAt = existing.getLastActiveAt();
            }
            userInterestMapper.upsert(to, tag.getTagType(), tag.getTagValue(), weight, activeAt);
        }
        for (UserInterest tag : source) {
            userInterestMapper.deleteByUidTag(from, tag.getTagType(), tag.getTagValue());
        }
        return new IdentityMergeResponse(true, from, to);
    }

    private UserProfile createProfile(String siteCode, String localUserId, String localUserName) {
        for (int attempt = 0; attempt < MAX_UID_ATTEMPTS; attempt++) {
            long nextNumber = userProfileMapper.selectMaxUidNumber() + 1;
            UserProfile profile = new UserProfile();
            profile.setUid("U" + Math.max(nextNumber, UID_BASE + 1));
            profile.setNickname(localUserName);
            profile.setSourceSite(siteCode);
            profile.setLocalUserId(localUserId);
            profile.setCreatedAt(LocalDateTime.now());
            try {
                userProfileMapper.insert(profile);
                return profile;
            } catch (DuplicateKeyException e) {
                // 并发建档：要么被别人抢先建好（回查返回），要么 UID 撞号（换号重试）
                UserProfile existing = userProfileMapper.selectBySiteAndLocal(siteCode, localUserId);
                if (existing != null) {
                    return existing;
                }
            }
        }
        throw new BizException(ErrorCode.STATE_CONFLICT, "UID 分配冲突，请重试");
    }
}
