package com.bookmgt;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.core.Ordered;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableCaching(order = Ordered.HIGHEST_PRECEDENCE)
@EnableScheduling
@MapperScan("com.bookmgt.mapper")
public class BookMgtApplication {
    public static void main(String[] args) {
        SpringApplication.run(BookMgtApplication.class, args);
    }
}
