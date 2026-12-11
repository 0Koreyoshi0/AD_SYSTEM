package com.adput.platform.match;

import com.adput.common.dto.AdTarget;
import com.adput.platform.ad.TargetParser;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 召回：先让 SQL 用「状态 + 排期 + 预算」把候选压到 500 条以内，
 * 再用内存过滤地域与时段（JSON 定向条件不适合在 SQL 里做）。
 */
@Service
public class RecallService {

    private final AdMapper adMapper;

    public RecallService(AdMapper adMapper) {
        this.adMapper = adMapper;
    }

    public List<AdCandidate> recall(String slotCode, String uid, LocalDateTime now, String region, Integer hour) {
        List<Ad> ads = adMapper.selectOnlineCandidates(now);
        List<AdCandidate> candidates = new ArrayList<>();
        for (Ad ad : ads) {
            AdTarget target = TargetParser.parse(ad.getTargetJson());
            if (!regionMatches(target, region) || !hourMatches(target, hour)) {
                continue;
            }
            candidates.add(new AdCandidate(ad.getId(), ad.getTitle(), ad.getCreativeUrl(), ad.getLandingUrl(),
                    ad.getBidPrice(),
                    ad.getImpressions() == null ? 0L : ad.getImpressions(),
                    ad.getClicks() == null ? 0L : ad.getClicks(),
                    target));
        }
        return candidates;
    }

    /** regions 为空视为通配；请求没带地域时只有通配广告才算命中。 */
    static boolean regionMatches(AdTarget target, String region) {
        if (target == null || target.regions() == null || target.regions().isEmpty()) {
            return true;
        }
        if (region == null || region.isBlank()) {
            return false;
        }
        return target.regions().stream().anyMatch(r -> r != null && r.equalsIgnoreCase(region.trim()));
    }

    /** hours 为空视为通配。 */
    static boolean hourMatches(AdTarget target, Integer hour) {
        if (target == null || target.hours() == null || target.hours().isEmpty() || hour == null) {
            return true;
        }
        return target.hours().contains(hour);
    }
}
