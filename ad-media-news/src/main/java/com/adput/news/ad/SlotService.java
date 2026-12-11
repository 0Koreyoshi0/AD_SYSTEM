package com.adput.news.ad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 广告位取数：30 秒本地缓存 + 任何异常降级。
 *
 * <p>手写 LRU（容量 1000）即可，不必为此引入 Caffeine。</p>
 */
@Service
public class SlotService {

    private static final Logger log = LoggerFactory.getLogger(SlotService.class);

    private final AdClient adClient;
    private final AdFallback adFallback;
    private final long ttlMillis;
    private final int capacity;
    private final Map<String, Entry> cache;

    public SlotService(AdClient adClient, AdFallback adFallback,
                       @Value("${adput.news.cache-ttl-millis:30000}") long ttlMillis,
                       @Value("${adput.news.cache-capacity:1000}") int capacity) {
        this.adClient = adClient;
        this.adFallback = adFallback;
        this.ttlMillis = ttlMillis;
        this.capacity = capacity;
        this.cache = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
                return size() > SlotService.this.capacity;
            }
        };
    }

    public SlotAdsView ads(String slotCode, String uid) {
        if (uid == null || uid.isBlank()) {
            // 没有 UID 就不问平台：平台也做不了个性化，省一次跨站调用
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
            List<AdServeItemView> items = response.ads() == null ? List.of()
                    : response.ads().stream()
                    .map(item -> new AdServeItemView(item.adId(), item.title(), item.imgUrl(), item.clickUrl()))
                    .collect(Collectors.toList());
            view = new SlotAdsView(response.fallback(), items);
        } catch (RuntimeException e) {
            log.warn("平台投放接口不可用，使用本地占位广告：slot={}, cause={}", slotCode, e.toString());
            view = new SlotAdsView(true, adFallback.items(slotCode));
        }
        put(key, view);
        return view;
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
