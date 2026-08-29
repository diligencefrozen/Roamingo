package com.diligencefrozen.roamingo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class RoamingoApplication {

    public static void main(String[] args) {
        SpringApplication.run(RoamingoApplication.class, args);
    }
}
