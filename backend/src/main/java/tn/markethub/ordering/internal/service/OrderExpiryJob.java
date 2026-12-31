package tn.markethub.ordering.internal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OrderExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryJob.class);

    private final OrderService orderService;

    public OrderExpiryJob(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelayString = "${app.ordering.expiry-check-ms:60000}",
            initialDelayString = "${app.ordering.expiry-check-initial-delay-ms:60000}")
    public void expireOverdueOrders() {
        int expired = orderService.expireOverdueOrders();
        if (expired > 0) {
            log.info("Expired {} unpaid order(s) and released their stock", expired);
        }
    }
}

