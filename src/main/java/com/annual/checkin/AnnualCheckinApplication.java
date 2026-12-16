package com.annual.checkin;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.annual.checkin.mapper")
public class AnnualCheckinApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnnualCheckinApplication.class, args);
    }
}
