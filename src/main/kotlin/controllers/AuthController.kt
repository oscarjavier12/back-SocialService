package controllers

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import models.LoginRequest
import models.LoginResponse
import repositories.UsuarioRepository
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.Date

@RestController
@RequestMapping("/auth")
class AuthController(
    @Qualifier("usuarioRepo") private val usuarioRepo: UsuarioRepository,
    @Value("\${jwt.secret}") private val jwtSecret: String,
    @Value("\${jwt.issuer:ktor-api}") private val jwtIssuer: String,
    @Value("\${jwt.audience:ktor-audience}") private val jwtAudience: String
) {

    @PostMapping("/login")
    fun login(@RequestBody req: LoginRequest): ResponseEntity<Any> {
        val correoLimpio = req.correo.trim().lowercase()
        if (correoLimpio.isEmpty() || req.password.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(mapOf("error" to "Correo y contraseña requeridos"))
        }

        val authData = usuarioRepo.verifyCredentials(correoLimpio, req.password)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(mapOf("error" to "Credenciales inválidas"))

        val (userId, rawRol) = authData
        val rol = rawRol.ifBlank { "usuario" }
        val token = JWT.create()
            .withAudience(jwtAudience)
            .withIssuer(jwtIssuer)
            .withClaim("userId", userId)
            .withClaim("rol", rol)
            .withExpiresAt(Date(System.currentTimeMillis() + 3_600_000L))
            .sign(Algorithm.HMAC256(jwtSecret))

        return ResponseEntity.ok(LoginResponse(token = token, rol = rol))
    }
}