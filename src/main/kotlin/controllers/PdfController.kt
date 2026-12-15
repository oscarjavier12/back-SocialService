package controllers

import org.bson.types.ObjectId
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import repositories.NotFoundEntityException
import repositories.PdfService
import repositories.ProgramaRepository
import java.nio.charset.StandardCharsets

@RestController
class PdfController(
    @Qualifier("programaInternasRepo") private val internasRepo: ProgramaRepository,
    @Qualifier("programaExternasRepo") private val externasRepo: ProgramaRepository,
    private val pdfService: PdfService
) {

    // Subir (o reemplazar) el PDF de un programa. Se le agrega la hoja con el QR.
    @PostMapping("/programas_{origen}/{id}/pdf", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun subir(
        @PathVariable origen: String,
        @PathVariable id: String,
        @RequestParam("archivo") archivo: MultipartFile,
        @RequestParam("rotacion", defaultValue = "0") rotacion: Int
    ): Map<String, Any> {
        if (rotacion % 90 != 0) throw IllegalArgumentException("Giro inválido")
        val giro = ((rotacion % 360) + 360) % 360

        val oid = parseObjectId(id)
        val repo = repoDe(origen)
        val programa = repo.findById(oid) ?: throw NotFoundEntityException("No existe el programa")
        val subidoPor = SecurityContextHolder.getContext().authentication?.name ?: "desconocido"

        val codigo = pdfService.guardar(origen, id, archivo, programa, subidoPor, giro)
        repo.marcarPdf(oid, true).getOrThrow()
        return mapOf("tiene_pdf" to true, "codigo" to codigo)
    }

    // Ver / descargar el PDF (solo con sesión iniciada)
    @GetMapping("/programas_{origen}/{id}/pdf")
    fun ver(@PathVariable origen: String, @PathVariable id: String): ResponseEntity<ByteArray> {
        repoDe(origen)
        parseObjectId(id)
        val pdf = pdfService.leer(origen, id) ?: throw NotFoundEntityException("Este programa no tiene PDF")

        val disposicion = ContentDisposition.inline()
            .filename(pdf.nombre, StandardCharsets.UTF_8)
            .build()

        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
            .header("X-Content-Type-Options", "nosniff")
            .body(pdf.bytes)
    }

    // Quitar el PDF de un programa
    @DeleteMapping("/programas_{origen}/{id}/pdf")
    fun quitar(@PathVariable origen: String, @PathVariable id: String): Map<String, Boolean> {
        val oid = parseObjectId(id)
        val repo = repoDe(origen)
        pdfService.eliminar(origen, id)
        repo.marcarPdf(oid, false).getOrThrow()
        return mapOf("tiene_pdf" to false)
    }

    // PÚBLICO: lo que se abre al escanear el QR
    @GetMapping("/verificar/{codigo}")
    fun verificar(@PathVariable codigo: String): Map<String, Any?> =
        pdfService.verificar(codigo.lowercase()) ?: throw NotFoundEntityException("Código no encontrado")

    private fun repoDe(origen: String): ProgramaRepository = when (origen) {
        "internas" -> internasRepo
        "externas" -> externasRepo
        else -> throw NotFoundEntityException("Origen inválido")
    }

    private fun parseObjectId(id: String): ObjectId =
        try {
            ObjectId(id)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("id inválido")
        }
}
