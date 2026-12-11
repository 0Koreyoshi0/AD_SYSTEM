package com.adput.video.ad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 贴片广告取数：30 秒缓存 + 异常降级为空列表（视频照常播放，不插广告）。
 */
@Service
public class VideoSlotService {

    private static final Logger log = LoggerFactory.getLogger(VideoSlotService.class);
    public static final int SKIP_AFTER_SECONDS = 5;

    private final VideoAdClient adClient;
    private final long ttlMillis;
    private final int capacity;
    private final Map<String, Entry> cache;

    public VideoSlotService(VideoAdClient adClient,
                            @Value("${adput.video.cache-ttl-millis:30000}") long ttlMillis,
                            @Value("${adput.video.cache-capacity:1000}") int capacity) {
        this.adClient = adClient;
        this.ttlMillis = ttlMillis;
        this.capacity = capacity;
        this.cache = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
                return size() > VideoSlotService.this.capacity;
            }
        };
    }

    public SlotAdsView ads(String slotCode, String uid) {
        if (uid == null || uid.isBlank()) {
            return new SlotAdsView(false, List.of());
        }
        String key = slotCode + "|" + uid;
        Entry cached = get(key);
        if (cached != null) {
            return cached.view;
        }
        SlotAdsView view;
        try {
            var response = adClient.serve(slotCode, uid);
            List<PrerollView> ads = response.ads() == null ? List.of()
                    : response.ads().stream()
                    .map(item -> new PrerollView(item.adId(), item.title(), item.imgUrl(), item.clickUrl(),
                            SKIP_AFTER_SECONDS))
                    .collect(Collectors.toList());
            view = new SlotAdsView(response.fallback(), ads);
        } catch (RuntimeException e) {
            log.warn("平台投放接口不可用，本次不插广告：slot={}, cause={}", slotCode, e.toString());
            view = new SlotAdsView(true, List.of());
        }
        put(key, view);
        return view;
    }

    public PrerollView firstPreroll(String slotCode, String uid) {
        List<PrerollView> ads = ads(slotCode, uid).ads();
        return ads.isEmpty() ? null : ads.get(0);
    }

    private Entry get(String key) {
        synchronized (cache) {
            Entry entry = cache.get(key);
            if (entry == null) {
                return null;
            }
            if (entry.expireAt < System.currentTimeMillis()) {
                cache.remove(key);
                return null;
            }
            return entry;
        }
    }

    private void put(String key, SlotAdsView view) {
        synchronized (cache) {
            cache.put(key, new Entry(view, System.currentTimeMillis() + ttlMillis));
        }
    }

    private static final class Entry {
        private final SlotAdsView view;
        private final long expireAt;

        private Entry(SlotAdsView view, long expireAt) {
            this.view = view;
            this.expireAt = expireAt;
        }
    }
}
