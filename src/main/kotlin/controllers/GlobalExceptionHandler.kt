package controllers

import repositories.DuplicateEntityException
import repositories.NotFoundEntityException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.LocalDateTime

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleBadRequest(ex: IllegalArgumentException): ResponseEntity<Map<String, Any>> =
        ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(
                mapOf(
                    "timestamp" to LocalDateTime.now().toString(),
                    "status" to HttpStatus.BAD_REQUEST.value(),
                    "error" to "Bad Request",
                    "message" to (ex.message ?: "Datos inválidos")
                )
            )

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadableBody(ex: HttpMessageNotReadableException): ResponseEntity<Map<String, Any>> =
        ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(
                mapOf(
                    "timestamp" to LocalDateTime.now().toString(),
                    "status" to HttpStatus.BAD_REQUEST.value(),
                    "error" to "Bad Request",
                    "message" to "Cuerpo de la petición inválido o mal formado"
                )
            )

    @ExceptionHandler(DuplicateEntityException::class)
    fun handleConflict(ex: DuplicateEntityException): ResponseEntity<Map<String, Any>> =
        ResponseEntity.status(HttpStatus.CONFLICT)
            .body(
                mapOf(
                    "timestamp" to LocalDateTime.now().toString(),
                    "status" to HttpStatus.CONFLICT.value(),
                    "error" to "Conflict",
                    "message" to (ex.message ?: "El registro ya existe")
                )
            )

    @ExceptionHandler(NotFoundEntityException::class)
    fun handleNotFound(ex: NotFoundEntityException): ResponseEntity<Map<String, Any>> =
        ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(
                mapOf(
                    "timestamp" to LocalDateTime.now().toString(),
                    "status" to HttpStatus.NOT_FOUND.value(),
                    "error" to "Not Found",
                    "message" to (ex.message ?: "No existe")
                )
            )

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException::class)
    fun handleTooLarge(ex: org.springframework.web.multipart.MaxUploadSizeExceededException): ResponseEntity<Map<String, Any>> =
        ResponseEntity.status(413)
            .body(
                mapOf(
                    "timestamp" to LocalDateTime.now().toString(),
                    "status" to 413,
                    "error" to "Payload Too Large",
                    "message" to "El archivo es demasiado grande (máximo 10 MB)"
                )
            )

    @ExceptionHandler(Exception::class)
    fun handleGeneric(ex: Exception): ResponseEntity<Map<String, Any>> =
        ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(
                mapOf(
                    "timestamp" to LocalDateTime.now().toString(),
                    "status" to HttpStatus.INTERNAL_SERVER_ERROR.value(),
                    "error" to "Internal Server Error",
                    "message" to (ex.message ?: "Error interno del servidor")
                )
            )

    @ExceptionHandler(com.mongodb.MongoWriteException::class)
    fun handleMongoWrite(ex: com.mongodb.MongoWriteException): ResponseEntity<Map<String, Any>> =
        if (ex.code == 11000) handleConflict(DuplicateEntityException("El registro ya existe"))
        else handleGeneric(ex)
}
