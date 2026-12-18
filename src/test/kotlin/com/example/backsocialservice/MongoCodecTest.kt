package com.example.backsocialservice

import config.MongoConfig
import models.Instancia
import models.Programa
import models.Responsable
import models.Usuario
import org.bson.BsonArray
import org.bson.BsonDocument
import org.bson.BsonDocumentReader
import org.bson.BsonDocumentWriter
import org.bson.BsonInt32
import org.bson.BsonInt64
import org.bson.BsonNull
import org.bson.BsonObjectId
import org.bson.BsonString
import org.bson.codecs.DecoderContext
import org.bson.codecs.EncoderContext
import org.bson.types.ObjectId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class MongoCodecTest {

    private val registry = MongoConfig().codecRegistry

    @Test
    fun `codec registry decodes and encodes Instancia`() {
        val codec = registry.get(Instancia::class.java)
        assertNotNull(codec)

        val oid = ObjectId("507f1f77bcf86cd799439011")
        val doc = BsonDocument()
            .append("_id", BsonObjectId(oid))
            .append("nombre", BsonString("TecNM Oaxaca"))
            .append("rfc", BsonString("TEC123456ABC"))
            .append("extra_unknown_field", BsonString("ignored"))

        val decoded = codec.decode(BsonDocumentReader(doc), DecoderContext.builder().build())
        assertEquals(oid, decoded._id)
        assertEquals("TecNM Oaxaca", decoded.nombre)
        assertEquals("TEC123456ABC", decoded.rfc)

        val encoded = BsonDocument()
        codec.encode(BsonDocumentWriter(encoded), Instancia(nombre = "Nueva"), EncoderContext.builder().build())
        assertEquals("Nueva", encoded.getString("nombre").value)
        assertFalse(encoded.containsKey("_id"), "Null _id should not be encoded so MongoDB can generate it")
    }

    @Test
    fun `codec registry decodes and encodes Programa with nested Responsable`() {
        val codec = registry.get(Programa::class.java)
        assertNotNull(codec)

        val oid = ObjectId("507f1f77bcf86cd799439012")
        val instanciaOid = ObjectId("507f1f77bcf86cd799439011")
        val doc = BsonDocument()
            .append("_id", BsonObjectId(oid))
            .append("clave", BsonString("PRG-01"))
            .append("instancia_id", BsonObjectId(instanciaOid))
            .append("carreras_requeridas", BsonArray(listOf(BsonString("Sistemas"))))
            .append("beneficiarios_directos", BsonInt64(10L))
            .append(
                "responsable",
                BsonDocument()
                    .append("nombre", BsonString("Juan"))
                    .append("telefono_contacto", BsonString("9510000000"))
            )

        val decoded = codec.decode(BsonDocumentReader(doc), DecoderContext.builder().build())
        assertEquals(oid, decoded._id)
        assertEquals("PRG-01", decoded.clave)
        assertEquals(instanciaOid.toHexString(), decoded.instancia_id)
        assertEquals(listOf("Sistemas"), decoded.carreras_requeridas)
        assertEquals(10, decoded.beneficiarios_directos)
        assertEquals(1, decoded.cupos)
        assertEquals(Responsable(nombre = "Juan", telefono_contacto = "9510000000"), decoded.responsable)

        val encoded = BsonDocument()
        codec.encode(BsonDocumentWriter(encoded), decoded, EncoderContext.builder().build())
        assertEquals("PRG-01", encoded.getString("clave").value)
        assertEquals(1, encoded.getInt32("cupos").value)
        assertEquals("Juan", encoded.getDocument("responsable").getString("nombre").value)
    }

    @Test
    fun `codec registry handles cupos default when null and explicit value`() {
        val codec = registry.get(Programa::class.java)
        val docNull = BsonDocument()
            .append("clave", BsonString("PRG-02"))
            .append("cupos", BsonNull.VALUE)

        val decodedNull = codec.decode(BsonDocumentReader(docNull), DecoderContext.builder().build())
        assertEquals(1, decodedNull.cupos)

        val docConValor = BsonDocument()
            .append("clave", BsonString("PRG-03"))
            .append("cupos", BsonInt32(5))

        val decodedValor = codec.decode(BsonDocumentReader(docConValor), DecoderContext.builder().build())
        assertEquals(5, decodedValor.cupos)
    }

    @Test
    fun `codec registry decodes and encodes Usuario with default rol`() {
        val codec = registry.get(Usuario::class.java)
        assertNotNull(codec)

        val oid = ObjectId("507f1f77bcf86cd799439013")
        val doc = BsonDocument()
            .append("_id", BsonObjectId(oid))
            .append("correo", BsonString("admin@example.com"))
            .append("passwordHash", BsonString("\$2a\$12\$hash"))

        val decoded = codec.decode(BsonDocumentReader(doc), DecoderContext.builder().build())
        assertEquals(oid, decoded._id)
        assertEquals("admin@example.com", decoded.correo)
        assertEquals("usuario", decoded.rol)
    }
}
