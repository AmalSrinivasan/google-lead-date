
package com.inetz.googlesheetleadsync.config;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.utils.JwtAuthFilter;
import com.inetz.googlesheetleadsync.utils.JwtService;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtService jwt;
    private final UserRepository users;

    @Value("${app.cors.allowed-origin:http://localhost:5173}")
    private String frontendOrigin;

    public SecurityConfig(
            JwtService jwt,
            UserRepository users) {

        this.jwt = jwt;
        this.users = users;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http

            // JWT authentication does not use sessions.
            .csrf(csrf -> csrf.disable())

            .cors(cors -> cors.configurationSource(
                corsConfigurationSource()
            ))

            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            // Security error responses
            .exceptionHandling(ex -> ex

                .authenticationEntryPoint(
                    (request, response, exception) ->
                        error(
                            response,
                            401,
                            "Authentication required"
                        )
                )

                .accessDeniedHandler(
                    (request, response, exception) ->
                        error(
                            response,
                            403,
                            "Access denied"
                        )
                )
            )

            .authorizeHttpRequests(auth -> auth

                // 1. Allow framework error dispatches
                .dispatcherTypeMatchers(
                    DispatcherType.ERROR,
                    DispatcherType.FORWARD
                ).permitAll()

                // 2. Swagger UI - local development
                .requestMatchers(
                    "/swagger-ui.html",
                    "/swagger-ui/**",
                    "/v3/api-docs",
                    "/v3/api-docs/**",
                    "/v3/api-docs.yaml"
                ).permitAll()

                // 3. Login and refresh without JWT
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/login",
                    "/api/auth/refresh",
                    "/api/auth/logout"
                ).permitAll()

                // 4. Google Sheets webhook
                // Secret validation remains in LeadController.
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/leads/google-sheet"
                ).permitAll()

                // 5. User management
                // UserServiceImpl enforces:
                // SUPER_ADMIN creates ADMIN / COUNSELLOR
                // ADMIN creates COUNSELLOR only.
                .requestMatchers(
                    "/api/admin/users",
                    "/api/admin/users/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN"
                )

                // 7. Lead GET APIs
                // @PreAuthorize validates lead ownership.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/leads",
                    "/api/leads/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN",
                    "COUNSELLOR"
                )

                // 8. Follow-up GET APIs
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/follow-ups",
                    "/api/follow-ups/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN",
                    "COUNSELLOR"
                )

                // 9. Gmail history GET APIs
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/gmail-sender",
                    "/api/gmail-sender/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN",
                    "COUNSELLOR"
                )

                // 11. Lead management writes
                .requestMatchers(
                    "/api/leads",
                    "/api/leads/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN",
                    "COUNSELLOR"
                )

                // 12. Follow-up writes
                .requestMatchers(
                    "/api/follow-ups",
                    "/api/follow-ups/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN",
                    "COUNSELLOR"
                )

                // 13. Gmail sending
                .requestMatchers(HttpMethod.POST, "/api/gmail-sender/send")
                    .hasAnyRole("SUPER_ADMIN", "ADMIN", "COUNSELLOR")
                .requestMatchers(
                    "/api/gmail-sender",
                    "/api/gmail-sender/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN"
                )

                // 14. Groq AI
                // Admin-only until LmsQueryExecutor
                // enforces counsellor database scoping.
                .requestMatchers(
                    "/api/ai",
                    "/api/ai/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN"
                )
                
                //16 dashboard 
                .requestMatchers(
                	    HttpMethod.GET,
                        "/api/dashboard/overview",
                        "/api/dashboard/summary",
                        "/api/dashboard/lead-breakdown"
                	).hasAnyRole(
                			"SUPER_ADMIN",
                			"ADMIN"
                	)
                  
             //17 User's own dashboard
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/dashboard/my-performance",
                    "/api/dashboard/my-performance/summary"
                ).hasRole("COUNSELLOR")

                // Admin dashboards
                .requestMatchers(
                    "/api/dashboard/counsellors/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN"
                )
                
                //18 overall filter
                .requestMatchers(
                	    HttpMethod.GET,
                	    "/api/dashboard/analytics/filter",
                	    "/api/dashboard/analytics/filter/fields"
                	).hasAnyRole(
                			"SUPER_ADMIN",
                			"ADMIN"
                			)
                
                //19 today followups
                .requestMatchers(
                	    HttpMethod.GET,
                	    "/api/follow-ups/due-today"
                	).hasAnyRole(
                			"SUPER_ADMIN", 
                			"ADMIN", 
                			"COUNSELLOR"
                			)
                
                // 20. Reject unconfigured endpoints
                .requestMatchers("/api/lead-field-options", "/api/lead-field-options/**")
                    .hasAnyRole("SUPER_ADMIN", "ADMIN", "COUNSELLOR")
                .requestMatchers("/api/email-templates", "/api/email-templates/**")
                    .hasAnyRole("SUPER_ADMIN", "ADMIN", "COUNSELLOR")
                .anyRequest().denyAll()
                
               
                
            )

            // Validate JWT before protected requests.
            .addFilterBefore(
                new JwtAuthFilter(jwt, users),
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    private void error(
            HttpServletResponse response,
            int status,
            String message) throws IOException {

        response.setStatus(status);

        response.setContentType(
            "application/json;charset=UTF-8"
        );

        response.getWriter().write(
            "{\"error\":\"" + message + "\"}"
        );
    }

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config =
            new CorsConfiguration();

        config.setAllowedOrigins(
            List.of(frontendOrigin)
        );

        config.setAllowedMethods(
            List.of(
                "GET",
                "POST",
                "PUT",
                "PATCH",
                "DELETE",
                "OPTIONS"
            )
        );

        config.setAllowedHeaders(
            List.of(
                "Authorization",
                "Content-Type",
                "X-Webhook-Secret"
            )
        );

        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(
            "/**",
            config
        );

        return source;
    }
}
