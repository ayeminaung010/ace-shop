package com.example.demo.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http.formLogin(form -> form.loginPage("/login").usernameParameter("email").permitAll()
				.defaultSuccessUrl("/home", true));
		http.logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/").permitAll());
		http.authorizeHttpRequests(requests -> requests
				// static assets and uploaded images
				.requestMatchers("/app/**", "/vendor/**", "/images/**", "/uploads/**", "/favicon.ico", "/error")
				.permitAll()
				// public storefront and auth
				.requestMatchers("/", "/shop", "/shop/**", "/contact", "/contact/**", "/cart", "/cart/add", "/cart/update",
						"/login", "/signup", "/auth/**")
				.permitAll()
				// back office
				.requestMatchers("/admin/**", "/category/**", "/subcategory/**", "/brand/**", "/product/**",
						"/paymenttype/**", "/account/**", "/contactmessage/**", "/manageuser/**", "/order/**",
						"/payment/**")
				.hasAuthority("ADMIN")
				// customer area
				.requestMatchers("/user/**", "/cart/**", "/orderhistory/**", "/paymenthistory/**").hasAuthority("USER")
				.anyRequest().authenticated());
		return http.build();
	}
}
