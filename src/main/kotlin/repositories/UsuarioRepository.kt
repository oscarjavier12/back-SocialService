package repositories

import models.Usuario
import com.mongodb.MongoWriteException
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import org.bson.types.ObjectId
import org.mindrot.jbcrypt.BCrypt

class UsuarioRepository(
    private val collection: MongoCollection<Usuario>
) {
    fun findByCorreo(correo: String): Usuario? {
        val correoLimpio = correo.trim().lowercase()
        if (correoLimpio.isEmpty()) return null
        return collection.find(Filters.eq("correo", correoLimpio)).first()
    }

    fun findById(id: ObjectId): Usuario? {
        return collection.find(Filters.eq("_id", id)).first()
    }

    fun createUsuario(correo: String, passwordPlano: String, rol: String = "usuario"): Result<Usuario> {
        val correoLimpio = correo.trim().lowercase()
        if (correoLimpio.isEmpty() || passwordPlano.isBlank()) {
            return Result.failure(IllegalArgumentException("Correo y contraseña obligatorios"))
        }

        val existente = findByCorreo(correoLimpio)
        if (existente != null) {
            return Result.failure(DuplicateEntityException("El usuario ya existe"))
        }

        val hash = BCrypt.hashpw(passwordPlano, BCrypt.gensalt(12))
        val nuevo = Usuario(
            _id = ObjectId(),
            correo = correoLimpio,
            passwordHash = hash,
            rol = rol
        )

        return try {
            collection.insertOne(nuevo)
            Result.success(nuevo)
        } catch (e: MongoWriteException) {
            if (e.code == 11000) {
                Result.failure(DuplicateEntityException("El usuario ya existe"))
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun verifyCredentials(correo: String, passwordPlano: String): Pair<String, String>? {
        if (correo.isBlank() || passwordPlano.isBlank()) return null

        val usuario = findByCorreo(correo) ?: return null

        val coincide = try {
            BCrypt.checkpw(passwordPlano, usuario.passwordHash)
        } catch (_: Exception) {
            false
        }

        if (!coincide) return null

        val idStr = usuario._id?.toHexString() ?: return null
        return idStr to usuario.rol
    }
}