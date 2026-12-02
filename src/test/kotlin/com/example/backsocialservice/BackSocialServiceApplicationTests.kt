package com.example.backsocialservice

import models.Instancia
import org.bson.types.ObjectId
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder
import tools.jackson.databind.ObjectMapper

@SpringBootTest
class BackSocialServiceApplicationTests {

    @Autowired(required = false)
    var objectMapper: ObjectMapper? = null

    @Test
    fun contextLoads() {
    }

    @Test
    fun testObjectIdSerialization() {
        val instancia = Instancia(_id = ObjectId("507f1f77bcf86cd799439011"), nombre = "Test")
        if (objectMapper != null) {
            val json = objectMapper!!.writeValueAsString(instancia)
            println("Serialized Instancia: $json")
        }
    }
}
