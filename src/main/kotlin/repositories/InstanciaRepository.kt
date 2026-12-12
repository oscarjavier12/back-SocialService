package repositories

import models.Instancia
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import com.mongodb.client.model.Updates
import com.mongodb.client.model.Collation
import com.mongodb.client.model.CollationStrength
import com.mongodb.client.model.Sorts
import org.bson.types.ObjectId

class InstanciaRepository(
    private val collection: MongoCollection<Instancia>
) {
    private val allowedPatchFields = setOf(
        "nombre",
        "rfc",
        "responsable",
        "domicilio",
        "telefono",
        "correo"
    )
    private val ordenEs = Collation.builder()
        .locale("es")
        .collationStrength(CollationStrength.SECONDARY)
        .build()

    fun findAll(): List<Instancia> =
        collection.find()
            .sort(Sorts.ascending("nombre"))
            .collation(ordenEs)
            .toList()

    fun create(instancia: Instancia): Result<Instancia> {
        val nombreLimpio = instancia.nombre.orEmpty().trim()
        if (nombreLimpio.isEmpty()) {
            return Result.failure(IllegalArgumentException("El nombre de la instancia es obligatorio"))
        }

        val existe = collection.find(Filters.eq("nombre", nombreLimpio)).first()
        if (existe != null) {
            return Result.failure(DuplicateEntityException("La instancia ya existe"))
        }

        val aGuardar = instancia.copy(
            nombre = nombreLimpio,
            rfc = instancia.rfc?.trim()?.uppercase(),
            responsable = instancia.responsable?.trim(),
            domicilio = instancia.domicilio?.trim(),
            telefono = instancia.telefono?.trim(),
            correo = instancia.correo?.trim()?.lowercase()
        )

        collection.insertOne(aGuardar)
        return Result.success(aGuardar)
    }

    fun patchById(id: ObjectId, payload: Map<String, Any?>): Result<Long> {
        val safeUpdates = payload
            .filterKeys { key -> key in allowedPatchFields }
            .map { (key, value) -> Updates.set(key, value) }

        if (safeUpdates.isEmpty()) {
            return Result.failure(IllegalArgumentException("No hay campos válidos para actualizar"))
        }

        val result = collection.updateOne(Filters.eq("_id", id), Updates.combine(safeUpdates))
        if (result.matchedCount == 0L) {
            return Result.failure(NotFoundEntityException("No existe"))
        }
        return Result.success(result.modifiedCount)
    }

    fun deleteById(id: ObjectId): Result<Long> {
        val result = collection.deleteOne(Filters.eq("_id", id))
        if (result.deletedCount == 0L) {
            return Result.failure(NotFoundEntityException("No existe"))
        }
        return Result.success(result.deletedCount)
    }
}