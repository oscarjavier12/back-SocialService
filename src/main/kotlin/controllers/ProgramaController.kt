package controllers

import models.Programa
import repositories.PdfService
import repositories.ProgramaRepository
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
class ProgramaController(
    @Qualifier("programaInternasRepo") private val internasRepo: ProgramaRepository,
    @Qualifier("programaExternasRepo") private val externasRepo: ProgramaRepository,
    private val pdfService: PdfService
) {

    @GetMapping("/programas_internas")
    fun getInternas(): List<Programa> = internasRepo.findAll()

    @GetMapping("/programas_externas")
    fun getExternas(): List<Programa> = externasRepo.findAll()

    @PostMapping("/programas_internas")
    fun createInterno(@RequestBody body: Programa): ResponseEntity<Programa> =
        ResponseEntity.status(HttpStatus.CREATED).body(internasRepo.create(body).getOrThrow())

    @PostMapping("/programas_externas")
    fun createExterno(@RequestBody body: Programa): ResponseEntity<Programa> =
        ResponseEntity.status(HttpStatus.CREATED).body(externasRepo.create(body).getOrThrow())

    @PatchMapping("/programas_internas/{id}")
    fun patchInterno(
        @PathVariable id: String,
        @RequestBody payload: Map<String, Any?>
    ): Map<String, Long> =
        mapOf("modificados" to internasRepo.patchById(parseObjectId(id), payload).getOrThrow())

    @PatchMapping("/programas_externas/{id}")
    fun patchExterno(
        @PathVariable id: String,
        @RequestBody payload: Map<String, Any?>
    ): Map<String, Long> =
        mapOf("modificados" to externasRepo.patchById(parseObjectId(id), payload).getOrThrow())

    @DeleteMapping("/programas_internas/{id}")
    fun deleteInterno(@PathVariable id: String): Map<String, Long> {
        val eliminados = internasRepo.deleteById(parseObjectId(id)).getOrThrow()
        pdfService.eliminar("internas", id) // también se borra su PDF
        return mapOf("eliminados" to eliminados)
    }

    @DeleteMapping("/programas_externas/{id}")
    fun deleteExterno(@PathVariable id: String): Map<String, Long> {
        val eliminados = externasRepo.deleteById(parseObjectId(id)).getOrThrow()
        pdfService.eliminar("externas", id) // también se borra su PDF
        return mapOf("eliminados" to eliminados)
    }

    private fun parseObjectId(id: String): ObjectId =
        try {
            ObjectId(id)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("id inválido")
        }
}