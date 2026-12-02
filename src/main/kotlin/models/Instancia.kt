package models

import com.fasterxml.jackson.annotation.JsonProperty
import config.ObjectIdSerializer
import org.bson.types.ObjectId
import org.springframework.data.annotation.Id
import tools.jackson.databind.annotation.JsonSerialize

data class Instancia(
    @Id
    @get:JsonProperty("_id")
    @get:JsonSerialize(using = ObjectIdSerializer::class)
    val _id: ObjectId? = null,
    val id: String? = null,
    val nombre: String? = null,
    val rfc: String? = null,
    val responsable: String? = null,
    val domicilio: String? = null,
    val telefono: String? = null,
    val correo: String? = null
)
