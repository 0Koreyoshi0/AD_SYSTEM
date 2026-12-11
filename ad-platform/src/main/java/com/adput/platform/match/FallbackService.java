package com.adput.platform.match;

import com.adput.common.dto.AdServeItem;
import com.adput.platform.ad.mapper.AdMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.adput.platform.ad.model.Ad;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 兜底：定向完全没命中时，退化成「随便给几条在线广告」。
 * 媒体站宁可展示一条弱相关广告，也不该开天窗——所以接口仍返回 code=0。
 */
@Service
public class FallbackService {

    private final AdMapper adMapper;

    public FallbackService(AdMapper adMapper) {
        this.adMapper = adMapper;
    }

    public List<AdServeItem> pick(int limit) {
        QueryWrapper<Ad> wrapper = new QueryWrapper<>();
        wrapper.eq("status", "ONLINE").orderByDesc("bid_price").last("LIMIT " + Math.max(limit, 1));
        List<Ad> ads = adMapper.selectList(wrapper);
        return ads.stream()
                .map(ad -> new AdServeItem(ad.getId(), ad.getTitle(), ad.getCreativeUrl(), ad.getLandingUrl()))
                .collect(Collectors.toList());
    }
}
