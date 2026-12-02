package config

import org.bson.types.ObjectId
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.core.JsonGenerator
import tools.jackson.databind.JacksonModule
import tools.jackson.databind.SerializationContext
import tools.jackson.databind.ValueSerializer
import tools.jackson.databind.module.SimpleModule

class ObjectIdSerializer : ValueSerializer<ObjectId>() {
    override fun serialize(value: ObjectId?, gen: JsonGenerator, ctxt: SerializationContext) {
        if (value == null) {
            gen.writeNull()
        } else {
            gen.writeString(value.toHexString())
        }
    }
}

@Configuration
class JacksonObjectIdConfig {

    @Bean
    fun objectIdJacksonModule(): JacksonModule =
        SimpleModule("ObjectIdModule").apply {
            addSerializer(ObjectId::class.java, ObjectIdSerializer())
        }
}
