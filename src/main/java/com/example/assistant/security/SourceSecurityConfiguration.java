package com.example.assistant.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;

import java.util.Collection;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SourceSecurityConfiguration {

    @Bean
    SecurityFilterChain sourceApiSecurity(
            HttpSecurity http,
            ApiSecurityErrorHandler errorHandler,
            ObjectProvider<JwtAuthenticationConverter> converterProvider,
            @Value("${app.security.jwt.issuer-uri:}") String issuerUri
    ) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
                    if (issuerUri.isBlank()) {
                        authorize.requestMatchers(
                                "/api/v1/admin/**",
                                "/api/v1/civicdesk/**",
                                "/actuator/**"
                        ).denyAll();
                    } else {
                        authorize.requestMatchers(
                                org.springframework.http.HttpMethod.GET, "/api/v1/sources/**"
                        ).permitAll();
                        authorize.requestMatchers("/api/v1/civicdesk/**").authenticated();
                        authorize.requestMatchers("/api/v1/admin/**").authenticated();
                        authorize.requestMatchers("/actuator/metrics/**").hasRole("ADMIN");
                        authorize.requestMatchers("/actuator/**").denyAll();
                    }
                    authorize.anyRequest().permitAll();
                })
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler));
        if (!issuerUri.isBlank()) {
            http.sessionManagement(session ->
                            session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .oauth2ResourceServer(resourceServer -> resourceServer
                            .jwt(jwt -> jwt.jwtAuthenticationConverter(converterProvider.getObject()))
                            .authenticationEntryPoint(errorHandler));
        }
        return http.build();
    }

    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "app.security.jwt.issuer-uri")
    JwtDecoder sourceJwtDecoder(@Value("${app.security.jwt.issuer-uri}") String issuerUri) {
        return JwtDecoders.fromIssuerLocation(issuerUri);
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "app.security.jwt.issuer-uri")
    public JwtAuthenticationConverter sourceJwtAuthenticationConverter(
            @Value("${app.security.jwt.roles-claim:roles}") String rolesClaim
    ) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> mapRoles(jwt, rolesClaim));
        return converter;
    }

    private static Collection<GrantedAuthority> mapRoles(Jwt jwt, String rolesClaim) {
        Object claim = jwt.getClaims().get(rolesClaim);
        if (claim instanceof Collection<?> values) {
            return values.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .filter(role -> role.matches("[A-Z][A-Z0-9_]*"))
                    .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
        }
        if (claim instanceof String role && role.matches("[A-Z][A-Z0-9_]*")) {
            return List.of((GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role));
        }
        return List.of();
    }
}
