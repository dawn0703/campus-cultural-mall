package cn.edu.qhucraft;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Modular monolith entry point. No @MapperScan here: MyBatis mappers are
 * scanned only under the mysql profile by future persistence configuration.
 */
@SpringBootApplication
public class CampusCraftApplication {
    public static void main(String[] args) {
        SpringApplication.run(CampusCraftApplication.class, args);
    }
}
