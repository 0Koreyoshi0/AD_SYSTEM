package com.adput.platform.ad;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.SlotRegisterRequest;
import com.adput.common.dto.SlotRegisterResponse;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.identity.mapper.MediaSiteMapper;
import com.adput.platform.identity.model.MediaSite;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/** 广告位注册：slotCode 全局唯一，且必须挂在已注册的媒体站点上。 */
@Service
public class AdSlotService {

    private final AdSlotMapper adSlotMapper;
    private final MediaSiteMapper mediaSiteMapper;

    public AdSlotService(AdSlotMapper adSlotMapper, MediaSiteMapper mediaSiteMapper) {
        this.adSlotMapper = adSlotMapper;
        this.mediaSiteMapper = mediaSiteMapper;
    }

    public SlotRegisterResponse register(SlotRegisterRequest request) {
        if (request == null || isBlank(request.siteCode()) || isBlank(request.slotCode())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "siteCode 与 slotCode 不能为空");
        }
        MediaSite site = mediaSiteMapper.selectBySiteCode(request.siteCode().trim().toLowerCase());
        if (site == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "站点未注册：" + request.siteCode());
        }
        String slotCode = request.slotCode().trim().toLowerCase();
        if (adSlotMapper.selectBySlotCode(slotCode) != null) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "广告位已存在：" + slotCode);
        }
        AdSlot slot = new AdSlot();
        slot.setMediaSiteId(site.getId());
        slot.setSlotCode(slotCode);
        slot.setSlotName(slotCode);
        slot.setPageType(request.pageType());
        slot.setForm(request.form());
        slot.setWidth(request.width());
        slot.setHeight(request.height());
        slot.setBillingDefault(request.billingDefault() == null ? "CPM" : request.billingDefault().trim().toUpperCase());
        slot.setFloorPrice(request.floorPrice() == null ? BigDecimal.ZERO : request.floorPrice());
        slot.setStatus(1);
        adSlotMapper.insert(slot);
        return new SlotRegisterResponse(slot.getId(), slot.getSlotCode());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
