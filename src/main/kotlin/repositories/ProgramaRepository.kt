package repositories

import config.TextoFormato
import models.Programa
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import com.mongodb.client.model.Updates
import com.mongodb.client.model.Collation
import com.mongodb.client.model.CollationStrength
import com.mongodb.client.model.Sorts
import org.bson.types.ObjectId

class ProgramaRepository(
    private val collection: MongoCollection<Programa>
) {
    private val allowedPatchFields = setOf(
        "instancia_id",
        "instancia",
        "nombre",
        "area",
        "carreras_requeridas",
        "objetivo",
        "impacto_social",
        "responsable",
        "tipo_actividad",
        "compensacion_economica",
        "beneficiarios_directos",
        "beneficiarios_indirectos",
        "fecha_solicitud",
        "fecha_inicio",
        "fecha_termino",
        "cupos"
    )
    // Campos que aceptan <b>, <i>, <u>
    private val camposConFormato = setOf("nombre", "objetivo", "impacto_social")

    private val ordenEs = Collation.builder()
        .locale("es")
        .collationStrength(CollationStrength.SECONDARY)
        .build()

    fun findAll(): List<Programa> =
        collection.find()
            .sort(Sorts.ascending("nombre"))
            .collation(ordenEs)
            .toList()

    fun create(programa: Programa): Result<Programa> {
        val claveLimpia = programa.clave.orEmpty().trim()
        if (claveLimpia.isEmpty()) {
            return Result.failure(IllegalArgumentException("La clave del programa es obligatoria"))
        }

        val existe = collection.find(Filters.eq("clave", claveLimpia)).first()
        if (existe != null) {
            return Result.failure(DuplicateEntityException("La clave ya existe"))
        }

        val aGuardar = programa.copy(
            clave = claveLimpia,
            nombre = TextoFormato.limpiar(programa.nombre),
            area = programa.area?.trim(),
            objetivo = TextoFormato.limpiar(programa.objetivo),
            impacto_social = TextoFormato.limpiar(programa.impacto_social),
            tiene_pdf = false,
            cupos = programa.cupos ?: 1
        )

        collection.insertOne(aGuardar)
        return Result.success(aGuardar)
    }

    fun patchById(id: ObjectId, payload: Map<String, Any?>): Result<Long> {
        val safeUpdates = payload
            .filterKeys { key -> key in allowedPatchFields }
            .map { (key, value) ->
                val limpio = when {
                    key in camposConFormato && value is String -> TextoFormato.limpiar(value)
                    key == "cupos" && value == null -> 1
                    else -> value
                }
                Updates.set(key, limpio)
            }

        if (safeUpdates.isEmpty()) {
            return Result.failure(IllegalArgumentException("No hay campos válidos para actualizar"))
        }

        val result = collection.updateOne(Filters.eq("_id", id), Updates.combine(safeUpdates))
        if (result.matchedCount == 0L) {
            return Result.failure(NotFoundEntityException("No existe"))
        }
        return Result.success(result.modifiedCount)
    }

    fun findById(id: ObjectId): Programa? =
        collection.find(Filters.eq("_id", id)).first()

    // Lo usa PdfController (no se puede cambiar desde el PATCH normal)
    fun marcarPdf(id: ObjectId, tiene: Boolean): Result<Unit> {
        val resultado = collection.updateOne(Filters.eq("_id", id), Updates.set("tiene_pdf", tiene))
        if (resultado.matchedCount == 0L) {
            return Result.failure(NotFoundEntityException("No existe"))
        }
        return Result.success(Unit)
    }

    fun deleteById(id: ObjectId): Result<Long> {
        val result = collection.deleteOne(Filters.eq("_id", id))
        if (result.deletedCount == 0L) {
            return Result.failure(NotFoundEntityException("No existe"))
        }
        return Result.success(result.deletedCount)
    }
}