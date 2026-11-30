package com.cinema.order.task;

import com.cinema.order.entity.RefundRecord;
import com.cinema.order.mapper.RefundRecordMapper;
import com.cinema.order.service.RefundService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RefundRetryTask {

    private final RefundRecordMapper refundRecordMapper;
    private final RefundService refundService;

    @Scheduled(fixedDelay = 10000)
    public void retry() {
        List<RefundRecord> due = refundRecordMapper.selectDue(5, 20);
        for (RefundRecord refund : due) {
            try {
                refundService.processOne(refund.getId());
            } catch (Exception e) {
                log.warn("refund retry failed: {}", refund.getRefundNo(), e);
            }
        }
    }
}
