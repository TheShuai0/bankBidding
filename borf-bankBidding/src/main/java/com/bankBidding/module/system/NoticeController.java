package com.bankBidding.module.system;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.auth.UserContext;
import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.common.PageResult;
import com.bankBidding.common.R;
import com.bankBidding.module.home.HomeVO;
import com.bankBidding.module.system.entity.Notice;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.mapper.NoticeMapper;
import com.bankBidding.module.system.service.SeasonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "公告")
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeMapper noticeMapper;
    private final SeasonService seasonService;

    public NoticeController(NoticeMapper noticeMapper, SeasonService seasonService) {
        this.noticeMapper = noticeMapper;
        this.seasonService = seasonService;
    }

    @Operation(summary = "公告列表")
    @GetMapping
    public R<PageResult<HomeVO.NoticeItem>> list(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size) {
        UserContext.require();
        Season season = seasonService.current();
        // 顺带按时间窗推进轮次状态并补齐流程公告（幂等），保证列表打开就是最新的
        seasonService.rounds(season.getId());
        size = Math.min(Math.max(size, 1), 100);
        long total = noticeMapper.selectCount(Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getSeasonId, season.getId()));
        List<Notice> rows = noticeMapper.selectList(Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getSeasonId, season.getId())
                .orderByDesc(Notice::getPublishTime)
                .last("limit " + ((page - 1) * size) + "," + size));
        List<HomeVO.NoticeItem> items = rows.stream()
                .map(n -> new HomeVO.NoticeItem(n.getId(), n.getTitle(), n.getContent(),
                        n.getPublisher(), n.getPublishTime()))
                .toList();
        return R.ok(PageResult.of(items, total, page, size));
    }

    @Operation(summary = "公告详情")
    @GetMapping("/{id}")
    public R<HomeVO.NoticeItem> detail(@PathVariable Long id) {
        UserContext.require();
        Notice n = noticeMapper.selectById(id);
        if (n == null) {
            throw new BizException(ErrorCode.NOT_FOUND.code(), "公告不存在");
        }
        return R.ok(new HomeVO.NoticeItem(n.getId(), n.getTitle(), n.getContent(),
                n.getPublisher(), n.getPublishTime()));
    }
}