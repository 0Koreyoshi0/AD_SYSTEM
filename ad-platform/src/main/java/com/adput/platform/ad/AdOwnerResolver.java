package com.adput.platform.ad;

import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.adput.platform.auth.SysUser;
import com.adput.platform.auth.SysUserMapper;
import com.adput.platform.identity.SiteAuthService;
import com.adput.platform.identity.model.Member;
import org.springframework.stereotype.Component;

/**
 * 按签名站点解析广告归属：站点 → 会员 → 该会员下启用的 ADVERTISER 账号。
 *
 * <p>正常链路是电商站（siteCode=mall）替商家提交，因此归属由后端从签名推导，
 * 不信任请求体里的 memberId/advertiserId。</p>
 */
@Component
public class AdOwnerResolver {

    private final SiteAuthService siteAuthService;
    private final SysUserMapper sysUserMapper;

    public AdOwnerResolver(SiteAuthService siteAuthService, SysUserMapper sysUserMapper) {
        this.siteAuthService = siteAuthService;
        this.sysUserMapper = sysUserMapper;
    }

    /**
     * @param siteCode 签名头 X-Site-Code 对应的站点
     * @throws BizException 站点未登记（40103）或该会员未开通广告主账号（40002）
     */
    public AdOwner resolve(String siteCode) {
        Member member = siteAuthService.findBySiteCode(siteCode);
        if (member == null) {
            throw new BizException(ErrorCode.SITE_SECRET_INVALID, "站点未登记：" + siteCode);
        }
        SysUser advertiser = sysUserMapper.selectActiveAdvertiserByMember(member.getId());
        if (advertiser == null) {
            throw new BizException(ErrorCode.BIZ_RULE,
                    "站点 " + siteCode + " 未开通广告主账号，不能提交广告");
        }
        return new AdOwner(member.getId(), advertiser.getId());
    }
}
