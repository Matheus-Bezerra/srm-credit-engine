package dev.matheus.creditengine;

import org.springframework.boot.SpringApplication;

public class TestSrmCreditEngineApplication {

	public static void main(String[] args) {
		SpringApplication.from(SrmCreditEngineApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
