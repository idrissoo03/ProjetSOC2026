package tn.enicarthage.hopital.constantes;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ConstantesApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConstantesApplication.class, args);
    }
}
