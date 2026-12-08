package com.zevra.backend.security

import com.zevra.backend.user.model.User
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Instant

@Service
class JwtTokenService(
    private val jwtEncoder: JwtEncoder,
    private val jwtConfiguration: JwtConfiguration,
    private val clock: Clock
) {
    fun createAccessToken(user: User): AccessToken {
        val issuedAt = Instant.now(clock)
        val expiresAt = issuedAt.plusSeconds(jwtConfiguration.ttlSeconds)
        val claims = JwtClaimsSet.builder()
            .issuer(jwtConfiguration.issuerName())
            .subject(user.id.toString())
            .audience(listOf(jwtConfiguration.audienceName()))
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .claim("typ", "access")
            .build()
        val token = jwtEncoder.encode(JwtEncoderParameters.from(claims)).tokenValue
        return AccessToken(token, "Bearer", jwtConfiguration.ttlSeconds)
    }

    data class AccessToken(
        val accessToken: String,
        val tokenType: String,
        val expiresIn: Long
    )
}
