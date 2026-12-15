package com.example.backsocialservice

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import config.JacksonObjectIdConfig
import controllers.GlobalExceptionHandler
import controllers.InstanciaController
import controllers.PdfController
import controllers.ProgramaController
import models.Instancia
import models.Programa
import org.bson.types.ObjectId
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import plugins.SecurityConfig
import repositories.InstanciaRepository
import repositories.PdfArchivo
import repositories.PdfService
import repositories.ProgramaRepository
import java.util.Date

@WebMvcTest(controllers = [InstanciaController::class, ProgramaController::class, PdfController::class])
@Import(SecurityConfig::class, JacksonObjectIdConfig::class, GlobalExceptionHandler::class)
class SecurityConfigTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Value("\${jwt.secret}")
    private lateinit var jwtSecret: String

    @Value("\${jwt.issuer:ktor-api}")
    private lateinit var jwtIssuer: String

    @Value("\${jwt.audience:ktor-audience}")
    private lateinit var jwtAudience: String

    @MockitoBean(name = "instanciaInternasRepo")
    private lateinit var instanciaInternasRepo: InstanciaRepository

    @MockitoBean(name = "instanciaExternasRepo")
    private lateinit var instanciaExternasRepo: InstanciaRepository

    @MockitoBean(name = "programaInternasRepo")
    private lateinit var programaInternasRepo: ProgramaRepository

    @MockitoBean(name = "programaExternasRepo")
    private lateinit var programaExternasRepo: ProgramaRepository

    @MockitoBean
    private lateinit var pdfService: PdfService

    private fun generarTokenValido(userId: String = "507f1f77bcf86cd799439099", rol: String = "admin"): String =
        JWT.create()
            .withAudience(jwtAudience)
            .withIssuer(jwtIssuer)
            .withClaim("userId", userId)
            .withClaim("rol", rol)
            .withExpiresAt(Date(System.currentTimeMillis() + 60_000L))
            .sign(Algorithm.HMAC256(jwtSecret))

    @Test
    fun `GET endpoints require authentication and serialize ObjectId as hex string when authorized`() {
        val instanciaId = "507f1f77bcf86cd799439011"
        val programaId = "507f1f77bcf86cd799439012"
        val token = generarTokenValido()

        mockMvc.perform(get("/instancias_internas")).andExpect(status().isUnauthorized)
        mockMvc.perform(get("/instancias_externas")).andExpect(status().isUnauthorized)
        mockMvc.perform(get("/programas_internas")).andExpect(status().isUnauthorized)
        mockMvc.perform(get("/programas_externas")).andExpect(status().isUnauthorized)
        mockMvc.perform(get("/programas_internas/$programaId/pdf")).andExpect(status().isUnauthorized)
        mockMvc.perform(get("/programas_externas/$programaId/pdf")).andExpect(status().isUnauthorized)

        `when`(instanciaInternasRepo.findAll()).thenReturn(
            listOf(Instancia(_id = ObjectId(instanciaId), nombre = "TecNM"))
        )
        `when`(instanciaExternasRepo.findAll()).thenReturn(emptyList())
        `when`(programaInternasRepo.findAll()).thenReturn(
            listOf(Programa(_id = ObjectId(programaId), clave = "PRG-01"))
        )
        `when`(programaExternasRepo.findAll()).thenReturn(emptyList())
        `when`(pdfService.leer("internas", programaId)).thenReturn(
            PdfArchivo(bytes = byteArrayOf(1, 2, 3), nombre = "doc.pdf")
        )

        mockMvc.perform(
            get("/instancias_internas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0]._id").value(instanciaId))
            .andExpect(jsonPath("$[0].nombre").value("TecNM"))

        mockMvc.perform(
            get("/instancias_externas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        ).andExpect(status().isOk)

        mockMvc.perform(
            get("/programas_internas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0]._id").value(programaId))
            .andExpect(jsonPath("$[0].clave").value("PRG-01"))

        mockMvc.perform(
            get("/programas_externas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        ).andExpect(status().isOk)

        mockMvc.perform(
            get("/programas_internas/$programaId/pdf")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(content().contentType(MediaType.APPLICATION_PDF))
    }

    @Test
    fun `GET endpoints reject invalid or expired bearer tokens`() {
        mockMvc.perform(
            get("/instancias_internas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer token-invalido-o-expirado")
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.error").value("Token inválido o expirado"))
    }

    @Test
    fun `public verification GET endpoint does not require authentication`() {
        `when`(pdfService.verificar("abc123")).thenReturn(mapOf("valido" to true))

        mockMvc.perform(get("/verificar/abc123"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.valido").value(true))

        mockMvc.perform(
            get("/verificar/abc123")
                .header(HttpHeaders.AUTHORIZATION, "Bearer token-invalido-o-expirado")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.valido").value(true))
    }

    @Test
    fun `mutating endpoints still require authentication`() {
        mockMvc.perform(
            post("/instancias_internas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"nombre":"Test"}""")
        ).andExpect(status().isUnauthorized)

        mockMvc.perform(
            patch("/instancias_internas/507f1f77bcf86cd799439011")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"nombre":"Updated"}""")
        ).andExpect(status().isUnauthorized)

        mockMvc.perform(
            delete("/programas_internas/507f1f77bcf86cd799439011")
        ).andExpect(status().isUnauthorized)
    }
}
