package com.selimcagan.diagon.common.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

import javax.sql.DataSource;

/**
 * Zamanlanmış görevler (@Scheduled) ve dağıtık kilit (ShedLock).
 *
 * Backend birden fazla kopya çalıştığında her kopya aynı görevi tetikler. @SchedulerLock taşıyan
 * görev önce veritabanındaki shedlock tablosuna kilit yazar; kilidi alamayan kopya o turu atlar.
 * Böylece aynı görev aynı anda tek kopyada çalışır.
 */
@Configuration
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
public class SchedulingConfig {

    /** Kilit süresi veritabanının saatine göre hesaplanır; kopyaların saatleri farklı olsa da kilit doğru çalışır. */
    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .usingDbTime()
                .build());
    }
}
