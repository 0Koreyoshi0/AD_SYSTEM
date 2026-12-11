package com.adput.platform.identity;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.IdentityIssueResponse;
import com.adput.common.dto.IdentityVerifyResponse;
import com.adput.common.exception.BizException;
import com.adput.platform.identity.mapper.UserProfileMapper;
import com.adput.platform.identity.model.UserProfile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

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

    public IdentityService(UserProfileMapper userProfileMapper, TicketService ticketService) {
        this.userProfileMapper = userProfileMapper;
        this.ticketService = ticketService;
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
