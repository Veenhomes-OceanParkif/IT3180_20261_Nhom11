package com.bluemoon.common.integration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Đăng ký các bean mặc định cho hook liên module (bị override khi module thật xuất hiện). */
@Configuration
public class IntegrationDefaultsConfig {

    @Bean
    @ConditionalOnMissingBean(FinanceDebtCheckProvider.class)
    public FinanceDebtCheckProvider defaultFinanceDebtCheckProvider() {
        return new DefaultFinanceDebtCheckProvider();
    }

    @Bean
    @ConditionalOnMissingBean(FinanceSummaryQueryProvider.class)
    public FinanceSummaryQueryProvider defaultFinanceSummaryQueryProvider() {
        return new DefaultFinanceSummaryQueryProvider();
    }

    @Bean
    @ConditionalOnMissingBean(ParkingSummaryQueryProvider.class)
    public ParkingSummaryQueryProvider defaultParkingSummaryQueryProvider() {
        return new DefaultParkingSummaryQueryProvider();
    }

    @Bean
    @ConditionalOnMissingBean(ResidentReportQueryProvider.class)
    public ResidentReportQueryProvider defaultResidentReportQueryProvider() {
        return new DefaultResidentReportQueryProvider();
    }
}
