package com.example.backsocialservice

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import config.JacksonObjectIdConfig
import controllers.AuthController
import controllers.GlobalExceptionHandler
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import plugins.SecurityConfig
import repositories.UsuarioRepository
import tools.jackson.databind.ObjectMapper

@WebMvcTest(controllers = [AuthController::class])
@Import(SecurityConfig::class, JacksonObjectIdConfig::class, GlobalExceptionHandler::class)
class AuthControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Value("\${jwt.secret}")
    private lateinit var jwtSecret: String

    @Value("\${jwt.issuer:ktor-api}")
    private lateinit var jwtIssuer: String

    @Value("\${jwt.audience:ktor-audience}")
    private lateinit var jwtAudience: String

    @MockitoBean(name = "usuarioRepo")
    private lateinit var usuarioRepo: UsuarioRepository

    private fun verifyLoginReturnsTokenAndRol(correo: String, expectedRol: String, repoRol: String = expectedRol) {
        `when`(usuarioRepo.verifyCredentials(correo, "secret123"))
            .thenReturn("507f1f77bcf86cd799439099" to repoRol)

        val result = mockMvc.perform(
            post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"correo":"$correo","password":"secret123"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.token").isString)
            .andExpect(jsonPath("$.rol").value(expectedRol))
            .andReturn()

        val json = objectMapper.readTree(result.response.contentAsString)
        val token = json.get("token").asString()
        assertFalse(token.isBlank())

        val decoded = JWT.require(Algorithm.HMAC256(jwtSecret))
            .withAudience(jwtAudience)
            .withIssuer(jwtIssuer)
            .build()
            .verify(token)
        assertEquals(expectedRol, decoded.getClaim("rol").asString())
    }

    @Test
    fun `POST auth login returns token and rol for admin`() {
        verifyLoginReturnsTokenAndRol("admin@example.com", "admin")
    }

    @Test
    fun `POST auth login returns token and rol for usuario`() {
        verifyLoginReturnsTokenAndRol("user@example.com", "usuario")
    }

    @Test
    fun `POST auth login defaults blank rol to usuario`() {
        verifyLoginReturnsTokenAndRol("blank@example.com", "usuario", repoRol = "")
    }
}
