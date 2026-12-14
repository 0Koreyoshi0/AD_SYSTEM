package com.adput.platform.match;

import com.adput.common.dto.AdTarget;
import com.adput.platform.ad.SlotCodesParser;
import com.adput.platform.ad.TargetParser;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 召回：先让 SQL 用「状态 + 排期 + 预算」把候选压到 500 条以内，
 * 再用内存过滤「投放位置 / 地域 / 时段」（JSON 条件不适合在 SQL 里做）。
 *
 * <p>投放位置（需求终稿 §1）：广告主不选投放位时 {@code slot_codes} 为空，
 * 表示「全网任意站点任意广告位」，由平台在请求时现场分配（见 {@link AdServeService}）；
 * 配置了投放位的广告仍按人工配置投——只投自己列出来的位。</p>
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
        String code = slotCode == null ? null : slotCode.trim().toLowerCase();
        for (Ad ad : ads) {
            if (!placementMatches(ad, code)) {
                continue;
            }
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

    /**
     * 投放位置匹配：
     * <ul>
     *   <li>{@code slot_codes} 为空 = 广告主没选投放位 = 任意站点任意位（由平台现场分配）；</li>
     *   <li>配置了投放位则必须显式包含本位才算命中。</li>
     * </ul>
     */
    static boolean placementMatches(Ad ad, String slotCode) {
        if (slotCode == null || slotCode.isBlank()) {
            return false;
        }
        List<String> codes = SlotCodesParser.parse(ad.getSlotCodes());
        if (codes.isEmpty()) {
            return true;
        }
        return codes.stream()
                .anyMatch(code -> code != null && code.equalsIgnoreCase(slotCode));
    }

    /** 是否「自动投放」：没选投放位，由平台现场分配，命中后要写绑定表。 */
    public static boolean autoPlaced(Ad ad) {
        return SlotCodesParser.parse(ad.getSlotCodes()).isEmpty();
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
