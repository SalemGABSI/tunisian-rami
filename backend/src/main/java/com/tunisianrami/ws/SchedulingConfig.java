package com.tunisianrami.ws;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** Provides a small scheduler used to delay round transitions (the 8s pause). */
@Configuration
public class SchedulingConfig {

    @Bean
    @Primary
    public TaskScheduler gameTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("rami-sched-");
        scheduler.initialize();
        return scheduler;
    }
}
