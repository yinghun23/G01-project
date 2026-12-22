package com.g01.ticket.modules.ticket.write.service.impl;

import com.g01.ticket.modules.ticket.write.core.TicketWriteService;
import com.g01.ticket.modules.ticket.write.core.TicketWriteStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 把零依赖核心写服务注册为 Spring Bean，持久化交给 MyBatis 实现。 */
@Configuration
public class TicketWriteConfig {

    @Bean
    public TicketWriteService ticketWriteService(TicketWriteStore store) {
        return new TicketWriteService(store);
    }
}
