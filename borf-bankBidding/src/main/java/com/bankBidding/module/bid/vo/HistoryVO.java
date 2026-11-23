package com.bankBidding.module.bid.vo;

import java.util.List;

/** 我的竞标记录：三轮时间轴。 */
public record HistoryVO(
        String orgName,
        String orgClass,
        String className,
        String orgLevel,
        String contact,
        List<Node> rounds
) {
    public record Node(
            int roundNo,
            String status,
            String statusText,
            String submitTime,
            long step,
            Long gate,
            String gateText,
            boolean finalRound,
            String tip,
            int advPass,
            List<String> advFails,
            long cumTotal,
            long targetTotal,
            long allocTotal,
            List<Item> items
    ) {
    }

    public record Item(String code, String name, String color,
                       long add, long cum, long target, Boolean gateOk) {
    }
}