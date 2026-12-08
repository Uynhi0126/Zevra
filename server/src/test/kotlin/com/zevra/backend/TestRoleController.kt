package com.zevra.backend

import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/test/auth")
class TestRoleController {
    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    fun admin(): Map<String, String> = mapOf("status" to "allowed")
}
