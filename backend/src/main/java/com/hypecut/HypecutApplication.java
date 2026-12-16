package com.hypecut;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling // turns on @Scheduled methods (e.g. the chat activity report every 5 s)
public class HypecutApplication {

	public static void main(String[] args) {
		SpringApplication.run(HypecutApplication.class, args);
	}

}
