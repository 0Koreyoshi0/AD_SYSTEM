package com.adput.platform.identity;

import com.adput.common.sign.SignUtil;
import com.adput.platform.identity.mapper.ApiNonceMapper;
import com.adput.platform.identity.model.ApiNonce;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * nonce 去重：靠 {@code api_nonce} 的 (site_code, nonce) 唯一键实现，并发下也只会有一个成功。
 */
@Service
public class NonceService {

    private final ApiNonceMapper apiNonceMapper;

    public NonceService(ApiNonceMapper apiNonceMapper) {
        this.apiNonceMapper = apiNonceMapper;
    }

    /** @return true=首次出现（放行）；false=重放（42901）。 */
    public boolean register(String siteCode, String nonce, long ts) {
        ApiNonce record = new ApiNonce();
        record.setSiteCode(siteCode);
        record.setNonce(nonce);
        record.setTs(ts);
        record.setCreatedAt(LocalDateTime.now());
        try {
            apiNonceMapper.insert(record);
        } catch (DuplicateKeyException e) {
            return false;
        }
        cleanup(ts);
        return true;
    }

    private void cleanup(long ts) {
        long before = ts - SignUtil.WINDOW_MS * 2;
        if (before > 0) {
            apiNonceMapper.deleteBefore(before);
        }
    }
}
