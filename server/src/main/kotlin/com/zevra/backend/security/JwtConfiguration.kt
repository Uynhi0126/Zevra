package com.zevra.backend.security

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.jwk.OctetSequenceKey
import com.nimbusds.jose.jwk.KeyUse
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.proc.SecurityContext
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jwt.proc.DefaultJWTProcessor
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtEncodingException
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jwt.JwtClaimValidator
import org.springframework.security.oauth2.jwt.JwtValidators
import java.util.Base64

@Configuration
class JwtConfiguration(
    @Value("\${zevra.jwt.secret:}") private val encodedSecret: String,
    @Value("\${zevra.jwt.issuer:}") private val issuer: String,
    @Value("\${zevra.jwt.audience:}") private val audience: String,
    @Value("\${zevra.jwt.ttl-seconds:3600}") val ttlSeconds: Long
) {
    private val secretBytes: ByteArray by lazy {
        require(encodedSecret.isNotBlank()) {
            "ZEVRA_JWT_SECRET is required and must contain a Base64-encoded 256-bit key"
        }
        val decoded = try {
            Base64.getDecoder().decode(encodedSecret.trim())
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("ZEVRA_JWT_SECRET must be valid Base64")
        }
        require(decoded.size >= 32) {
            "ZEVRA_JWT_SECRET decodes to fewer than 32 bytes"
        }
        decoded
    }

    private val jwk: OctetSequenceKey by lazy {
        OctetSequenceKey.Builder(secretBytes)
            .keyID("zevra-hs256")
            .keyUse(KeyUse.SIGNATURE)
            .algorithm(JWSAlgorithm.HS256)
            .build()
    }

    @Bean
    fun jwtEncoder(): JwtEncoder {
        return object : JwtEncoder {
            override fun encode(parameters: JwtEncoderParameters): Jwt {
                return try {
                    val sourceClaims = parameters.claims.claims
                    val nimbusClaims = sourceClaims.mapValues { (_, value) ->
                        when (value) {
                            is java.time.Instant -> value.epochSecond
                            else -> value
                        }
                    }
                    val claimsSet = JWTClaimsSet.parse(nimbusClaims)
                    val header = JWSHeader.Builder(JWSAlgorithm.HS256)
                        .type(JOSEObjectType.JWT)
                        .keyID(jwk.keyID)
                        .build()
                    val signed = SignedJWT(header, claimsSet)
                    signed.sign(MACSigner(secretBytes))
                    val encoded = signed.serialize()
                    val issuedAt = sourceClaims["iat"] as? java.time.Instant
                    val expiresAt = sourceClaims["exp"] as? java.time.Instant
                    Jwt(encoded, issuedAt, expiresAt, header.toJSONObject(), sourceClaims)
                } catch (ex: Exception) {
                    throw JwtEncodingException("Unable to encode access token", ex)
                }
            }
        }
    }

    @Bean
    fun jwtDecoder(): JwtDecoder {
        require(issuer.isNotBlank()) { "ZEVRA_JWT_ISSUER must not be blank" }
        require(audience.isNotBlank()) { "ZEVRA_JWT_AUDIENCE must not be blank" }
        require(ttlSeconds in 1..86400) { "ZEVRA_JWT_TTL_SECONDS must be between 1 and 86400" }

        val decoder = NimbusJwtDecoder
            .withSecretKey(jwk.toSecretKey())
            .macAlgorithm(MacAlgorithm.HS256)
            .build()
        val issuerValidator = JwtValidators.createDefaultWithIssuer(issuer)
        val audienceValidator = JwtClaimValidator<List<String>>("aud") { claims ->
            claims != null && claims.contains(audience)
        }
        decoder.setJwtValidator(DelegatingOAuth2TokenValidator(issuerValidator, audienceValidator))
        return decoder
    }

    fun issuerName(): String = issuer
    fun audienceName(): String = audience
}
