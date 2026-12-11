package com.adput.platform.identity;

import com.adput.platform.identity.mapper.MediaSiteMapper;
import com.adput.platform.identity.mapper.MemberMapper;
import com.adput.platform.identity.model.MediaSite;
import com.adput.platform.identity.model.Member;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 站点身份解析：把请求头里的 siteCode 换成会员，再用会员的 app_secret 验签。
 *
 * <p>平台自己的调用（siteCode=platform）没有 media_site 登记，按固定 member_code 取。</p>
 */
@Service
public class SiteAuthService {

    private final MemberMapper memberMapper;
    private final MediaSiteMapper mediaSiteMapper;

    @Value("${adput.platform.site-code:platform}")
    private String platformSiteCode;

    @Value("${adput.platform.member-code:M_PLATFORM_001}")
    private String platformMemberCode;

    public SiteAuthService(MemberMapper memberMapper, MediaSiteMapper mediaSiteMapper) {
        this.memberMapper = memberMapper;
        this.mediaSiteMapper = mediaSiteMapper;
    }

    /** @return 对应会员；站点未登记返回 null（拦截器翻译成 40103）。 */
    public Member findBySiteCode(String siteCode) {
        if (siteCode == null || siteCode.isBlank()) {
            return null;
        }
        if (platformSiteCode.equals(siteCode)) {
            return memberMapper.selectByMemberCode(platformMemberCode);
        }
        MediaSite site = mediaSiteMapper.selectBySiteCode(siteCode);
        if (site == null) {
            return null;
        }
        return memberMapper.selectById(site.getMemberId());
    }
}
