package config

import com.mongodb.MongoClientSettings
import com.mongodb.client.MongoClient
import com.mongodb.client.MongoDatabase
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import models.Instancia
import models.Programa
import models.Usuario
import org.bson.codecs.configuration.CodecRegistries
import org.bson.codecs.configuration.CodecRegistry
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.CommandLineRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import repositories.InstanciaRepository
import repositories.ProgramaRepository
import repositories.UsuarioRepository

@Configuration
class MongoConfig {

    val codecRegistry: CodecRegistry = CodecRegistries.fromRegistries(
        CodecRegistries.fromProviders(KotlinDataClassCodecProvider()),
        MongoClientSettings.getDefaultCodecRegistry()
    )

    @Bean("dbInternas")
    fun dbInternas(mongoClient: MongoClient): MongoDatabase =
        mongoClient.getDatabase("instancias_internas").withCodecRegistry(codecRegistry)

    @Bean("dbExternas")
    fun dbExternas(mongoClient: MongoClient): MongoDatabase =
        mongoClient.getDatabase("instancias_externas").withCodecRegistry(codecRegistry)

    @Bean("dbAuth")
    fun dbAuth(mongoClient: MongoClient): MongoDatabase =
        mongoClient.getDatabase("auth_db").withCodecRegistry(codecRegistry)

    @Bean
    fun ensureMongoIndexes(
        @Qualifier("dbInternas") dbInternas: MongoDatabase,
        @Qualifier("dbExternas") dbExternas: MongoDatabase,
        @Qualifier("dbAuth") dbAuth: MongoDatabase
    ): CommandLineRunner = CommandLineRunner {
        val uniqueIndex = IndexOptions().unique(true)

        dbInternas.getCollection("Programas")
            .createIndex(Indexes.ascending("clave"), uniqueIndex)
        dbInternas.getCollection("Instancias")
            .createIndex(Indexes.ascending("nombre"), uniqueIndex)

        dbExternas.getCollection("Programas")
            .createIndex(Indexes.ascending("clave"), uniqueIndex)
        dbExternas.getCollection("Instancias")
            .createIndex(Indexes.ascending("nombre"), uniqueIndex)

        dbAuth.getCollection("Usuario")
            .createIndex(Indexes.ascending("correo"), uniqueIndex)
    }

    @Bean("instanciaInternasRepo")
    fun instanciaInternasRepo(@Qualifier("dbInternas") dbInternas: MongoDatabase): InstanciaRepository =
        InstanciaRepository(dbInternas.getCollection("Instancias", Instancia::class.java))

    @Bean("instanciaExternasRepo")
    fun instanciaExternasRepo(@Qualifier("dbExternas") dbExternas: MongoDatabase): InstanciaRepository =
        InstanciaRepository(dbExternas.getCollection("Instancias", Instancia::class.java))

    @Bean("programaInternasRepo")
    fun programaInternasRepo(@Qualifier("dbInternas") dbInternas: MongoDatabase): ProgramaRepository =
        ProgramaRepository(dbInternas.getCollection("Programas", Programa::class.java))

    @Bean("programaExternasRepo")
    fun programaExternasRepo(@Qualifier("dbExternas") dbExternas: MongoDatabase): ProgramaRepository =
        ProgramaRepository(dbExternas.getCollection("Programas", Programa::class.java))

    @Bean("usuarioRepo")
    fun usuarioRepo(@Qualifier("dbAuth") dbAuth: MongoDatabase): UsuarioRepository =
        UsuarioRepository(dbAuth.getCollection("Usuario", Usuario::class.java))
}
