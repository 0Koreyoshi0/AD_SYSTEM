package com.adput.platform.member;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.MemberRegisterRequest;
import com.adput.common.dto.MemberRegisterResponse;
import com.adput.common.dto.PageView;
import com.adput.common.exception.BizException;
import com.adput.platform.identity.mapper.MediaSiteMapper;
import com.adput.platform.identity.mapper.MemberMapper;
import com.adput.platform.identity.model.MediaSite;
import com.adput.platform.identity.model.Member;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** 会员入驻与列表。注册成功时一次性发放 app_secret。 */
@Service
public class MemberService {

    private static final Set<String> MEMBER_TYPES = Set.of("MERCHANT", "MEDIA");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberMapper memberMapper;
    private final MediaSiteMapper mediaSiteMapper;

    public MemberService(MemberMapper memberMapper, MediaSiteMapper mediaSiteMapper) {
        this.memberMapper = memberMapper;
        this.mediaSiteMapper = mediaSiteMapper;
    }

    public MemberRegisterResponse register(MemberRegisterRequest request) {
        if (request == null || isBlank(request.memberName()) || isBlank(request.siteCode())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "memberName 与 siteCode 不能为空");
        }
        String memberType = request.memberType() == null ? "MEDIA" : request.memberType().trim().toUpperCase();
        if (!MEMBER_TYPES.contains(memberType)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "memberType 只能是 MERCHANT 或 MEDIA");
        }
        String siteCode = request.siteCode().trim().toLowerCase();
        if (mediaSiteMapper.selectBySiteCode(siteCode) != null) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "站点已注册：" + siteCode);
        }

        String prefix = "M_" + siteCode.toUpperCase() + "_";
        long seq = memberMapper.selectCount(new QueryWrapper<Member>().likeRight("member_code", prefix)) + 1;
        String memberCode = String.format("%s%03d", prefix, seq);
        String appSecret = newSecret();

        Member member = new Member();
        member.setMemberCode(memberCode);
        member.setMemberName(request.memberName().trim());
        member.setMemberType(memberType);
        member.setAppSecret(appSecret);
        member.setStatus(1);
        try {
            memberMapper.insert(member);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "会员编码已存在，请重试");
        }

        MediaSite site = new MediaSite();
        site.setMemberId(member.getId());
        site.setSiteCode(siteCode);
        site.setSiteName(member.getMemberName());
        site.setStatus(1);
        mediaSiteMapper.insert(site);

        return new MemberRegisterResponse(memberCode, appSecret, siteCode);
    }

    public PageView<MemberView> page(int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        long total = memberMapper.selectCount(null);
        QueryWrapper<Member> wrapper = new QueryWrapper<>();
        wrapper.orderByAsc("id").last("LIMIT " + safeSize + " OFFSET " + ((long) (safePage - 1) * safeSize));
        List<Member> rows = memberMapper.selectList(wrapper);
        List<MemberView> views = rows.stream().map(this::toView).collect(Collectors.toList());
        return new PageView<>(views, total, safePage, safeSize);
    }

    private MemberView toView(Member member) {
        MediaSite site = mediaSiteMapper.selectList(
                        new QueryWrapper<MediaSite>().eq("member_id", member.getId()).last("LIMIT 1"))
                .stream().findFirst().orElse(null);
        return new MemberView(member.getMemberCode(), member.getMemberName(), member.getMemberType(),
                site == null ? null : site.getSiteCode(), member.getStatus());
    }

    private static String newSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
