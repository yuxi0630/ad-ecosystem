package com.adplatform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class AdPlatformApplication {

  public static void main(String[] args) {
    SpringApplication.run(AdPlatformApplication.class, args);
  }
}
