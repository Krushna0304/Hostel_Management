package com.krunity.HostelManagment.security;

import com.krunity.HostelManagment.repository.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.beans.factory.annotation.Value;

import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Value("${app.cors.allowed-origins}")
    private List<String> allowedOrigins;

    private final JwtUtils jwtUtil;
    private final UserRepository userRepository;
    private final UserDetailsService userDetailsService;
    private final SubscriptionAccessFilter subscriptionAccessFilter;
    private final MaintenanceModeFilter maintenanceModeFilter;

    public SecurityConfig(JwtUtils jwtUtil, UserRepository userRepository,
                          UserDetailsService userDetailsService,
                          SubscriptionAccessFilter subscriptionAccessFilter,
                          MaintenanceModeFilter maintenanceModeFilter) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
        this.userDetailsService = userDetailsService;
        this.subscriptionAccessFilter = subscriptionAccessFilter;
        this.maintenanceModeFilter = maintenanceModeFilter;
    }

    @Bean
    public JwtFilter jwtFilter() {
        return new JwtFilter(jwtUtil, userRepository);
    }

    // The filter is added explicitly to Spring Security below; do not also register it
    // as a servlet-container filter, where it would run before JWT authentication.
    @Bean
    public FilterRegistrationBean<SubscriptionAccessFilter> subscriptionAccessFilterRegistration(
            SubscriptionAccessFilter subscriptionAccessFilter
    ) {
        FilterRegistrationBean<SubscriptionAccessFilter> registration = new FilterRegistrationBean<>(subscriptionAccessFilter);
        registration.setEnabled(false);
        return registration;
    }

    // Like subscription access, maintenance checks must run after JWT authentication.
    @Bean
    public FilterRegistrationBean<MaintenanceModeFilter> maintenanceModeFilterRegistration(
            MaintenanceModeFilter maintenanceModeFilter
    ) {
        FilterRegistrationBean<MaintenanceModeFilter> registration = new FilterRegistrationBean<>(maintenanceModeFilter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Self-service signup and login are public; all account records and changes require authentication.
                         .requestMatchers(HttpMethod.GET,"/","/error","/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/users", "/users/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/subscriptions/plans", "/api/subscriptions/plans/*/versions").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/subscriptions/register").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/subscriptions/webhook").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/notifications/msg91").permitAll()
                        .requestMatchers("/api/agreements/qr/**").permitAll()
                        .requestMatchers("/api/password-reset/**").permitAll()
                        .requestMatchers("/tenant/cash-payment-otp/**").permitAll()
                        .requestMatchers("/api/payments/create-order").permitAll()
                        .requestMatchers("/api/agreements/*/accept").permitAll()
                        .requestMatchers("/api/agreements/*/reject").permitAll()
                        .requestMatchers("/api/support/external/**").permitAll()
                        .requestMatchers("/owner/subscription/plans").permitAll()
                        .requestMatchers("/api/mfa/**").permitAll()
                        .requestMatchers("/admin/**").authenticated()
                        .requestMatchers("/tenant/**").authenticated()
                        .requestMatchers("/owner/reports/**").authenticated()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtFilter(), UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(subscriptionAccessFilter, JwtFilter.class)
                .addFilterAfter(maintenanceModeFilter, SubscriptionAccessFilter.class)
                .userDetailsService(userDetailsService)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins); // Add your frontend URL
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setExposedHeaders(List.of("*")); // Expose all headers

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

}
