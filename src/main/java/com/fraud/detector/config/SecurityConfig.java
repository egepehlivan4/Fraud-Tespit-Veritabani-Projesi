package com.fraud.detector.config;

import com.fraud.detector.security.RoleBasedSuccessHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.ExceptionMappingAuthenticationFailureHandler;

import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * Seed veride sifreler "{noop}1234" seklinde duz metin olarak hazir (db/fraud_db.sql).
     * DelegatingPasswordEncoder bu onek sayesinde onlari degistirmeden dogrular;
     * admin panelinden eklenen/guncellenen sifreler ise "{bcrypt}" oneki ile
     * hashlenerek saklanir (KullaniciService).
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/js/**").permitAll()
                .requestMatchers("/musteri/**").hasRole("MUSTERI")
                .requestMatchers("/analist/**").hasAnyRole("ANALIST", "ADMIN")
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .successHandler(new RoleBasedSuccessHandler())
                .failureHandler(girisHatasiYonlendirici())
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?cikis")
                .permitAll()
            );
        return http.build();
    }

    /**
     * Pasif (aktif = false) hesap icin ayri mesaj: /login?pasif. Diger hatalar /login?error.
     * Not: Spring Security pasiflik kontrolunu sifreden once yapar; pasif hesapta sifre
     * yanlis olsa da bu mesaj gorunur (demo icin bilincli tercih).
     */
    private ExceptionMappingAuthenticationFailureHandler girisHatasiYonlendirici() {
        ExceptionMappingAuthenticationFailureHandler h = new ExceptionMappingAuthenticationFailureHandler();
        h.setDefaultFailureUrl("/login?error");
        h.setExceptionMappings(Map.of(DisabledException.class.getName(), "/login?pasif"));
        return h;
    }
}
