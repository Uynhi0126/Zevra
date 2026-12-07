package com.zevra.backend.auth.service

import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets

@Component
class PasswordPolicy {
    fun validate(password: String): String? {
        val characterCount = password.codePointCount(0, password.length)
        if (characterCount < 8) return "Password must be at least 8 characters."
        if (password.toByteArray(StandardCharsets.UTF_8).size > 72) {
            return "Password must not exceed 72 UTF-8 bytes."
        }
        return null
    }
}
