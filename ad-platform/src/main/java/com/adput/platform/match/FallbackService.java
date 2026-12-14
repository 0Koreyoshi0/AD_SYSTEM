package com.adput.platform.match;

import com.adput.common.dto.AdServeItem;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 兜底（v1.1 §九）：候选为空时在本位广告池里挑几条弱相关广告。
 *
 * <p>只在「仍在投放」的池子里挑：{@code status=ONLINE} ∧ 排期内 ∧ 预算未耗尽。
 * 绝不把已结束/已耗尽的广告塞给媒体——那等于越权展示并产生不该有的曝光与扣费。</p>
 *
 * <p>池子也空时返回空列表，由媒体站渲染平台占位素材（不上报、不计费）。</p>
 */
@Service
public class FallbackService {

    private static final int MAX_PICK = 10;

    private final AdMapper adMapper;

    public FallbackService(AdMapper adMapper) {
        this.adMapper = adMapper;
    }

    public List<AdServeItem> pick(String slotCode, int limit) {
        List<Ad> ads = adMapper.selectOnlineCandidates(LocalDateTime.now());
        if (ads.isEmpty()) {
            return List.of();
        }
        int size = Math.min(Math.max(limit, 1), MAX_PICK);
        return ads.stream()
                // 投放范围是硬约束：没配本位的广告，兜底也不能出现（§九 第 1 条）
                .filter(ad -> RecallService.placementMatches(ad, slotCode))
                .sorted(Comparator.comparing(Ad::getBidPrice, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Ad::getId))
                .limit(size)
                .map(ad -> new AdServeItem(ad.getId(), ad.getTitle(), ad.getCreativeUrl(), ad.getLandingUrl()))
                .collect(Collectors.toList());
    }
}
