package com.zevra.backend.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder

@Configuration
class PasswordConfig {

    @Bean
    fun passwordEncoder(
        @Value("\${zevra.auth.bcrypt-strength:12}") strength: Int
    ): PasswordEncoder {
        require(strength in 4..31) { "zevra.auth.bcrypt-strength must be between 4 and 31" }
        return BCryptPasswordEncoder(strength)
    }
}
