package com.adput.video.feed;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.PageView;
import com.adput.video.ad.PrerollView;
import com.adput.video.ad.VideoSlotService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 视频流。一次 feed 只取 1 条贴片素材（不是每条视频都请求平台），避免把 QPS 放大十倍。
 */
@RestController
@RequestMapping("/api/video")
public class VideoController {

    private static final String PREROLL_SLOT = "video_preroll";

    private final VideoMapper videoMapper;
    private final VideoSlotService videoSlotService;

    public VideoController(VideoMapper videoMapper, VideoSlotService videoSlotService) {
        this.videoMapper = videoMapper;
        this.videoSlotService = videoSlotService;
    }

    @GetMapping("/feed")
    public ApiResult<PageView<FeedItem>> feed(@RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "10") int size,
                                              @RequestParam(required = false) String uid) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 20);
        QueryWrapper<Video> wrapper = new QueryWrapper<>();
        wrapper.orderByDesc("created_at", "id")
                .last("LIMIT " + safeSize + " OFFSET " + ((long) (safePage - 1) * safeSize));
        List<Video> videos = videoMapper.selectList(wrapper);

        PrerollView preroll = uid == null || uid.isBlank()
                ? null : videoSlotService.firstPreroll(PREROLL_SLOT, uid);
        List<FeedItem> items = videos.stream()
                .map(video -> new FeedItem(video.getId(), video.getAuthor(), video.getCaption(),
                        video.getCoverUrl(), video.getVideoUrl(), video.getDuration(), video.getLikeCnt(), preroll))
                .collect(Collectors.toList());
        return ApiResult.ok(new PageView<>(items, videoMapper.selectCount(null), safePage, safeSize));
    }

    /** 视频流条目，preroll 可能为 null（未登录或平台不可用）。 */
    public record FeedItem(long id, String author, String caption, String coverUrl, String videoUrl,
                           Integer duration, Long likeCnt, PrerollView preroll) {
    }
}
