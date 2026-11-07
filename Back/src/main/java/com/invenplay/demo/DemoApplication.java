package com.invenplay.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/**
 * La autenticación la resuelve el login propio contra la base de datos y la
 * sesión HTTP. Se excluye el usuario "user" generado por Spring Boot para
 * no dejar una credencial de desarrollo activa en producción.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class DemoApplication {

	public static void main(String[] args) {
		SpringApplication.run(DemoApplication.class, args);
	}

}
