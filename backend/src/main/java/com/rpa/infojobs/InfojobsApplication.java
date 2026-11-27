package com.rpa.infojobs;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@Slf4j
public class InfojobsApplication {

    public static void main(String[] args) {
        SpringApplication.run(InfojobsApplication.class, args);
        log.info("InfoJobs RPA iniciado. Health: /actuator/health");
    }
}
