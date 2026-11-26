package com.nexavory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class NexavoryApplication {

	public static void main(String[] args) {
		SpringApplication.run(NexavoryApplication.class, args);
	}

}
