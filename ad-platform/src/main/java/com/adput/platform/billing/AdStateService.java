package com.adput.platform.billing;

import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.springframework.stereotype.Service;

/**
 * 广告状态流转：余额耗尽 → EXHAUSTED；排期结束 → EXPIRED。两个方法都幂等。
 */
@Service
public class AdStateService {

    private final AdMapper adMapper;

    public AdStateService(AdMapper adMapper) {
        this.adMapper = adMapper;
    }

    /** ONLINE → EXHAUSTED（幂等：只有当前是 ONLINE 才动）。 */
    public boolean markExhausted(long adId) {
        Ad patch = new Ad();
        patch.setStatus("EXHAUSTED");
        return adMapper.update(patch,
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad>()
                        .eq("id", adId).eq("status", "ONLINE")) > 0;
    }

    /** ONLINE → EXPIRED（幂等）。 */
    public boolean markExpired(long adId) {
        Ad patch = new Ad();
        patch.setStatus("EXPIRED");
        return adMapper.update(patch,
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad>()
                        .eq("id", adId).eq("status", "ONLINE")) > 0;
    }

    /** 定时任务用：把所有排期已过但还挂 ONLINE 的广告收掉，返回条数。 */
    public int expireOutdated(java.time.LocalDateTime now) {
        Ad patch = new Ad();
        patch.setStatus("EXPIRED");
        return adMapper.update(patch,
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad>()
                        .eq("status", "ONLINE").lt("schedule_end", now));
    }
}
