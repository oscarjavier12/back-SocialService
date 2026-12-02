package com.example.backsocialservice

import config.JacksonObjectIdConfig
import controllers.InstanciaController
import controllers.ProgramaController
import models.Instancia
import models.Programa
import org.bson.types.ObjectId
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import plugins.SecurityConfig
import repositories.InstanciaRepository
import repositories.ProgramaRepository

@WebMvcTest(controllers = [InstanciaController::class, ProgramaController::class])
@Import(SecurityConfig::class, JacksonObjectIdConfig::class)
class SecurityConfigTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean(name = "instanciaInternasRepo")
    private lateinit var instanciaInternasRepo: InstanciaRepository

    @MockitoBean(name = "instanciaExternasRepo")
    private lateinit var instanciaExternasRepo: InstanciaRepository

    @MockitoBean(name = "programaInternasRepo")
    private lateinit var programaInternasRepo: ProgramaRepository

    @MockitoBean(name = "programaExternasRepo")
    private lateinit var programaExternasRepo: ProgramaRepository

    @Test
    fun `GET endpoints do not require authentication and serialize ObjectId as hex string`() {
        val instanciaId = "507f1f77bcf86cd799439011"
        val programaId = "507f1f77bcf86cd799439012"

        `when`(instanciaInternasRepo.findAll()).thenReturn(
            listOf(Instancia(_id = ObjectId(instanciaId), nombre = "TecNM"))
        )
        `when`(instanciaExternasRepo.findAll()).thenReturn(emptyList())
        `when`(programaInternasRepo.findAll()).thenReturn(
            listOf(Programa(_id = ObjectId(programaId), clave = "PRG-01"))
        )
        `when`(programaExternasRepo.findAll()).thenReturn(emptyList())

        mockMvc.perform(get("/instancias_internas"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0]._id").value(instanciaId))
            .andExpect(jsonPath("$[0].nombre").value("TecNM"))

        mockMvc.perform(get("/instancias_externas")).andExpect(status().isOk)

        mockMvc.perform(get("/programas_internas"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0]._id").value(programaId))
            .andExpect(jsonPath("$[0].clave").value("PRG-01"))

        mockMvc.perform(get("/programas_externas")).andExpect(status().isOk)
    }

    @Test
    fun `GET endpoints ignore invalid or expired bearer tokens`() {
        `when`(instanciaInternasRepo.findAll()).thenReturn(emptyList())

        mockMvc.perform(
            get("/instancias_internas")
                .header("Authorization", "Bearer token-invalido-o-expirado")
        ).andExpect(status().isOk)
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
