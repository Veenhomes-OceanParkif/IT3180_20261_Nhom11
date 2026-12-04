package com.bluemoon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * BlueMoon Apartment Management System
 * Hệ thống Quản lý Chung cư BlueMoon
 * Sprint 1 – Modular Monolith Backend
 */
@SpringBootApplication
@EnableJpaAuditing
@EnableAsync
@EnableScheduling
public class BlueMoonApplication {

    public static void main(String[] args) {
        SpringApplication.run(BlueMoonApplication.class, args);
    }
}
