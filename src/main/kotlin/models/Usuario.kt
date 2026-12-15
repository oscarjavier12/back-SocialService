package models

import com.fasterxml.jackson.annotation.JsonProperty
import config.ObjectIdSerializer
import org.bson.types.ObjectId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Field
import tools.jackson.databind.annotation.JsonSerialize

data class Usuario(
    @Id
    @get:JsonProperty("_id")
    @get:JsonSerialize(using = ObjectIdSerializer::class)
    val _id: ObjectId? = null,
    val correo: String,
    @Field("passwordHash")
    val passwordHash: String,
    val rol: String = "usuario"
)

data class LoginRequest(
    val correo: String,
    val password: String
)

data class LoginResponse(
    val token: String,
    val rol: String
)
