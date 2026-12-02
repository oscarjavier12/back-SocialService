package models

import org.bson.types.ObjectId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Field

data class Responsable(
    val id: String? = null,
    val nombre: String? = null,
    val correo: String? = null,
    @Field("telefono_contacto")
    val telefono_contacto: String? = null,
    @Field("telefono_oficina")
    val telefono_oficina: String? = null
)