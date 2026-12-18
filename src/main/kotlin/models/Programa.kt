package models

import com.fasterxml.jackson.annotation.JsonProperty
import config.ObjectIdSerializer
import org.bson.types.ObjectId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Field
import tools.jackson.databind.annotation.JsonSerialize

data class Programa(
    @Id
    @get:JsonProperty("_id")
    @get:JsonSerialize(using = ObjectIdSerializer::class)
    val _id: ObjectId? = null,
    val clave: String? = null,
    @Field("instancia_id")
    val instancia_id: String? = null,
    val instancia: String? = null,
    val nombre: String? = null,
    val area: String? = null,
    @Field("carreras_requeridas")
    val carreras_requeridas: List<String>? = null,
    val objetivo: String? = null,
    @Field("impacto_social")
    val impacto_social: String? = null,
    val responsable: Responsable? = null,
    @Field("tipo_actividad")
    val tipo_actividad: String? = null,
    @Field("compensacion_economica")
    val compensacion_economica: String? = null,
    @Field("beneficiarios_directos")
    val beneficiarios_directos: Int? = null,
    @Field("beneficiarios_indirectos")
    val beneficiarios_indirectos: Int? = null,
    @Field("fecha_solicitud")
    val fecha_solicitud: String? = null,
    @Field("fecha_inicio")
    val fecha_inicio: String? = null,
    @Field("fecha_termino")
    val fecha_termino: String? = null,
    @Field("tiene_pdf")
    val tiene_pdf: Boolean? = null,
    val cupos: Int? = 1
)