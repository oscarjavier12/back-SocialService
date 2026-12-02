package controllers

import models.Instancia
import repositories.InstanciaRepository
import org.bson.types.ObjectId
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class InstanciaController(
    @Qualifier("instanciaInternasRepo") private val internasRepo: InstanciaRepository,
    @Qualifier("instanciaExternasRepo") private val externasRepo: InstanciaRepository
) {

    @GetMapping("/instancias_internas")
    fun getInternas(): List<Instancia> = internasRepo.findAll()

    @GetMapping("/instancias_externas")
    fun getExternas(): List<Instancia> = externasRepo.findAll()

    @PostMapping("/instancias_internas")
    fun createInterna(@RequestBody body: Instancia): ResponseEntity<Instancia> =
        ResponseEntity.status(HttpStatus.CREATED).body(internasRepo.create(body).getOrThrow())

    @PostMapping("/instancias_externas")
    fun createExterna(@RequestBody body: Instancia): ResponseEntity<Instancia> =
        ResponseEntity.status(HttpStatus.CREATED).body(externasRepo.create(body).getOrThrow())

    @PatchMapping("/instancias_internas/{id}")
    fun patchInterna(
        @PathVariable id: String,
        @RequestBody payload: Map<String, Any?>
    ): Map<String, Long> =
        mapOf("modificados" to internasRepo.patchById(parseObjectId(id), payload).getOrThrow())

    @PatchMapping("/instancias_externas/{id}")
    fun patchExterna(
        @PathVariable id: String,
        @RequestBody payload: Map<String, Any?>
    ): Map<String, Long> =
        mapOf("modificados" to externasRepo.patchById(parseObjectId(id), payload).getOrThrow())

    @DeleteMapping("/instancias_internas/{id}")
    fun deleteInterna(@PathVariable id: String): Map<String, Long> =
        mapOf("eliminados" to internasRepo.deleteById(parseObjectId(id)).getOrThrow())

    @DeleteMapping("/instancias_externas/{id}")
    fun deleteExterna(@PathVariable id: String): Map<String, Long> =
        mapOf("eliminados" to externasRepo.deleteById(parseObjectId(id)).getOrThrow())

    private fun parseObjectId(id: String): ObjectId =
        try {
            ObjectId(id)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("id inválido")
        }
}