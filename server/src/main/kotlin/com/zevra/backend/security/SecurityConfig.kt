package com.zevra.backend.security

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationFilter

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig(
    private val accountBearerFilter: AccountBearerFilter,
    private val authRateLimitFilter: AuthRateLimitFilter,
    private val objectMapper: ObjectMapper,
    @Value("\${zevra.cors.allowed-origins:}") private val allowedOriginsValue: String
) {
    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val configuration = CorsConfiguration().apply {
            allowedOrigins = allowedOriginsValue.split(',')
                .map(String::trim)
                .filter(String::isNotEmpty)
            allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            allowedHeaders = listOf("Authorization", "Content-Type")
            allowCredentials = false
            maxAge = 3600
        }
        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", configuration)
        }
    }

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        val authenticationEntryPoint = StructuredAuthenticationEntryPoint(objectMapper)
        val accessDeniedHandler = StructuredAccessDeniedHandler(objectMapper)
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .cors { }
            .authorizeHttpRequests {
                it.requestMatchers(HttpMethod.GET, "/api/v1/health").permitAll()
                it.requestMatchers(HttpMethod.POST, "/api/v1/auth/register").permitAll()
                it.requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated()
                it.requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/v1/categories").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/v1/businesses").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/v1/businesses/**").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/v1/availability/**").permitAll()
                it.requestMatchers("/test/auth/**").authenticated()
                it.anyRequest().authenticated()
            }
            .oauth2ResourceServer {
                it.authenticationEntryPoint(authenticationEntryPoint)
                it.accessDeniedHandler(accessDeniedHandler)
                it.jwt { }
            }
            .exceptionHandling {
                it.authenticationEntryPoint(authenticationEntryPoint)
                it.accessDeniedHandler(accessDeniedHandler)
            }
        http.addFilterAfter(accountBearerFilter, BearerTokenAuthenticationFilter::class.java)
        http.addFilterBefore(authRateLimitFilter, BearerTokenAuthenticationFilter::class.java)
        return http.build()
    }
}
