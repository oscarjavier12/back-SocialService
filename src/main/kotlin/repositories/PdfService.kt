package repositories

import com.mongodb.client.MongoCollection
import com.mongodb.client.MongoDatabase
import com.mongodb.client.gridfs.GridFSBucket
import com.mongodb.client.gridfs.GridFSBuckets
import com.mongodb.client.gridfs.model.GridFSUploadOptions
import com.mongodb.client.model.Filters
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.Updates
import models.Programa
import org.bson.Document
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class PdfArchivo(val nombre: String, val bytes: ByteArray)

/**
 * Guarda los PDF en MongoDB (GridFS) y lleva el registro de verificación:
 *  - Cada PDF subido recibe una hoja final con un QR y un código único.
 *  - En la colección "Verificaciones" se guarda: código, fecha, huella SHA-256 del archivo final, etc.
 */
@Service
class PdfService(
    @Qualifier("dbInternas") dbInternas: MongoDatabase,
    @Qualifier("dbExternas") dbExternas: MongoDatabase,
    @Value("\${app.verificacion.url-base:https://sitvogest.mireparto.online}") urlBase: String
) {
    companion object {
        const val MAX_BYTES = 10L * 1024 * 1024 // 10 MB
        private val CODIGO = Regex("^[0-9a-f]{16}\$")
        private val ZONA = ZoneId.of("America/Mexico_City")
    }

    private val urlBase = urlBase.trimEnd('/')
    private val random = SecureRandom()

    private val buckets: Map<String, GridFSBucket> = mapOf(
        "internas" to GridFSBuckets.create(dbInternas, "pdfs"),
        "externas" to GridFSBuckets.create(dbExternas, "pdfs")
    )

    private val verificaciones: Map<String, MongoCollection<Document>> = mapOf(
        "internas" to dbInternas.getCollection("Verificaciones"),
        "externas" to dbExternas.getCollection("Verificaciones")
    )

    init {
        val unico = IndexOptions().unique(true)
        verificaciones.values.forEach { it.createIndex(Indexes.ascending("codigo"), unico) }
    }

    private fun bucket(origen: String): GridFSBucket =
        buckets[origen] ?: throw NotFoundEntityException("Origen inválido")

    private fun registro(origen: String): MongoCollection<Document> =
        verificaciones[origen] ?: throw NotFoundEntityException("Origen inválido")

    /** Devuelve el código de verificación generado. */
    fun guardar(
        origen: String,
        idPrograma: String,
        archivo: MultipartFile,
        programa: Programa,
        subidoPor: String
    ): String {
        if (archivo.isEmpty) throw IllegalArgumentException("El archivo está vacío")
        if (archivo.size > MAX_BYTES) throw IllegalArgumentException("El PDF no puede pesar más de 10 MB")

        val original = archivo.bytes
        // Un PDF real siempre empieza con "%PDF-" (no nos fiamos solo de la extensión)
        if (original.size < 5 || String(original, 0, 5, Charsets.US_ASCII) != "%PDF-") {
            throw IllegalArgumentException("El archivo no es un PDF válido")
        }

        val b = bucket(origen)
        val codigo = generarCodigo()
        val ahora = OffsetDateTime.now(ZONA)
        val fechaTexto = ahora.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))

        // 1) Se agrega la hoja con el QR al final del PDF
        val sellado = PdfSello.agregarHojaDeVerificacion(
            original, "$urlBase/verificar/$codigo", codigo, fechaTexto
        )
        // 2) La huella se calcula sobre el archivo FINAL (el que se guarda y se descarga)
        val huella = sha256(sellado)

        // 3) Si ya había un PDF, se reemplaza (su constancia anterior queda como "no vigente")
        eliminar(origen, idPrograma)

        val nombreArchivo = (archivo.originalFilename ?: "programa.pdf").take(150)
        val opciones = GridFSUploadOptions()
            .metadata(Document("nombreOriginal", nombreArchivo).append("codigo", codigo))
        b.uploadFromStream(idPrograma, ByteArrayInputStream(sellado), opciones)

        registro(origen).insertOne(
            Document()
                .append("codigo", codigo)
                .append("programa_id", idPrograma)
                .append("programa_clave", programa.clave)
                .append("programa_nombre", programa.nombre)
                .append("instancia", programa.instancia)
                .append("sha256", huella)
                .append("fecha_subida", ahora.toString())
                .append("subido_por", subidoPor)
                .append("nombre_archivo", nombreArchivo)
                .append("vigente", true)
        )
        return codigo
    }

    fun leer(origen: String, idPrograma: String): PdfArchivo? {
        val b = bucket(origen)
        val f = b.find(Filters.eq("filename", idPrograma)).first() ?: return null
        val salida = ByteArrayOutputStream()
        b.downloadToStream(f.objectId, salida)
        val nombre = f.metadata?.getString("nombreOriginal") ?: "programa.pdf"
        return PdfArchivo(nombre, salida.toByteArray())
    }

    /** Borra el archivo y marca su constancia como no vigente (el historial se conserva). */
    fun eliminar(origen: String, idPrograma: String) {
        val b = bucket(origen)
        for (f in b.find(Filters.eq("filename", idPrograma)).toList()) {
            b.delete(f.objectId)
        }
        registro(origen).updateMany(
            Filters.and(Filters.eq("programa_id", idPrograma), Filters.eq("vigente", true)),
            Updates.combine(
                Updates.set("vigente", false),
                Updates.set("fecha_baja", OffsetDateTime.now(ZONA).toString())
            )
        )
    }

    /** Datos PÚBLICOS de una constancia (no incluye quién lo subió). */
    fun verificar(codigo: String): Map<String, Any?>? {
        if (!CODIGO.matches(codigo)) return null
        for ((origen, col) in verificaciones) {
            val d = col.find(Filters.eq("codigo", codigo)).first() ?: continue
            return mapOf(
                "codigo" to codigo,
                "origen" to origen,
                "vigente" to d.getBoolean("vigente", false),
                "fecha_subida" to d.getString("fecha_subida"),
                "fecha_baja" to d.getString("fecha_baja"),
                "sha256" to d.getString("sha256"),
                "nombre_archivo" to d.getString("nombre_archivo"),
                "programa" to mapOf(
                    "clave" to d.getString("programa_clave"),
                    "nombre" to d.getString("programa_nombre"),
                    "instancia" to d.getString("instancia")
                )
            )
        }
        return null
    }

    private fun generarCodigo(): String {
        val bytes = ByteArray(8)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
