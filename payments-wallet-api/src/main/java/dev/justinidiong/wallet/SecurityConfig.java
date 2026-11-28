package dev.justinidiong.wallet;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean UserDetailsService users(PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(
            User.withUsername(System.getenv().getOrDefault("WALLET_API_USER", "demo")).password(encoder.encode(System.getenv().getOrDefault("WALLET_API_PASSWORD", "change-me"))).roles("CUSTOMER").build(),
            User.withUsername(System.getenv().getOrDefault("WALLET_ADMIN_USER", "admin")).password(encoder.encode(System.getenv().getOrDefault("WALLET_ADMIN_PASSWORD", "change-me-too"))).roles("ADMIN").build());
    }
    @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable()).authorizeHttpRequests(auth -> auth
            .requestMatchers("/", "/index.html", "/*.css", "/*.js", "/swagger-ui/**", "/v3/api-docs/**", "/actuator/health", "/api/v1/webhooks/**").permitAll()
            .anyRequest().authenticated()).httpBasic(Customizer.withDefaults()).build();
    }
}
