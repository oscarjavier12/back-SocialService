package config

import org.bson.BsonDocumentReader
import org.bson.BsonReader
import org.bson.BsonWriter
import org.bson.Document
import org.bson.codecs.Codec
import org.bson.codecs.DecoderContext
import org.bson.codecs.EncoderContext
import org.bson.codecs.configuration.CodecProvider
import org.bson.codecs.configuration.CodecRegistry
import org.bson.types.ObjectId
import org.springframework.data.mongodb.core.mapping.Field
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KProperty1
import kotlin.reflect.KType
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible

class KotlinDataClassCodecProvider : CodecProvider {

    override fun <T : Any> get(clazz: Class<T>, registry: CodecRegistry): Codec<T>? {
        if (clazz.isPrimitive || clazz.isArray || clazz.isInterface || clazz.isEnum) return null
        val name = clazz.name
        if (name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("org.bson.")) return null

        val kClass = try {
            clazz.kotlin
        } catch (_: Throwable) {
            return null
        }

        val isData = try {
            kClass.isData
        } catch (_: Throwable) {
            false
        }
        if (!isData) return null

        val constructor = kClass.primaryConstructor ?: return null
        return KotlinDataClassCodec(clazz, kClass, constructor, registry)
    }

    private class KotlinDataClassCodec<T : Any>(
        private val clazz: Class<T>,
        kClass: KClass<T>,
        private val constructor: KFunction<T>,
        private val registry: CodecRegistry
    ) : Codec<T> {

        private val documentCodec: Codec<Document> by lazy { registry.get(Document::class.java) }

        private val propertyByName: Map<String, KProperty1<T, *>> =
            kClass.memberProperties.associateBy { it.name }.onEach { (_, prop) -> prop.isAccessible = true }

        private data class ParamBinding<T : Any>(
            val param: KParameter,
            val bsonName: String,
            val prop: KProperty1<T, *>?
        )

        private val bindings: List<ParamBinding<T>> = constructor.parameters.map { param ->
            val propName = param.name ?: ""
            val prop = propertyByName[propName]
            val fieldAnnotation = prop?.findAnnotation<Field>() ?: param.findAnnotation<Field>()
            val bsonName = fieldAnnotation?.value?.takeIf { it.isNotBlank() }
                ?: fieldAnnotation?.name?.takeIf { it.isNotBlank() }
                ?: propName
            ParamBinding(param, bsonName, prop)
        }

        init {
            constructor.isAccessible = true
        }

        override fun getEncoderClass(): Class<T> = clazz

        override fun encode(writer: BsonWriter, value: T, encoderContext: EncoderContext) {
            val doc = toDocument(value)
            documentCodec.encode(writer, doc, encoderContext)
        }

        override fun decode(reader: BsonReader, decoderContext: DecoderContext): T {
            val doc = documentCodec.decode(reader, decoderContext)
            return fromDocument(doc)
        }

        private fun toDocument(value: Any): Document {
            val doc = Document()
            val targetClass = value::class
            val props = targetClass.memberProperties.associateBy { it.name }
            val params = targetClass.primaryConstructor?.parameters.orEmpty()
            for (param in params) {
                val propName = param.name ?: continue
                @Suppress("UNCHECKED_CAST")
                val prop = props[propName] as? KProperty1<Any, *> ?: continue
                prop.isAccessible = true
                val propValue = prop.get(value) ?: continue
                val fieldAnnotation = prop.findAnnotation<Field>() ?: param.findAnnotation<Field>()
                val bsonName = fieldAnnotation?.value?.takeIf { it.isNotBlank() }
                    ?: fieldAnnotation?.name?.takeIf { it.isNotBlank() }
                    ?: propName
                doc[bsonName] = toBsonValue(propValue)
            }
            return doc
        }

        private fun toBsonValue(value: Any): Any = when {
            value is List<*> -> value.map { item -> item?.let { toBsonValue(it) } }
            value is Map<*, *> -> Document().apply {
                value.forEach { (k, v) -> if (k != null) put(k.toString(), v?.let { toBsonValue(it) }) }
            }
            value::class.isData -> toDocument(value)
            else -> value
        }

        private fun fromDocument(doc: Document): T {
            val args = mutableMapOf<KParameter, Any?>()
            for (binding in bindings) {
                val hasKey = doc.containsKey(binding.bsonName) || doc.containsKey(binding.param.name)
                val rawValue = when {
                    doc.containsKey(binding.bsonName) -> doc[binding.bsonName]
                    doc.containsKey(binding.param.name) -> doc[binding.param.name]
                    else -> null
                }

                if (!hasKey || rawValue == null) {
                    if (!binding.param.isOptional && binding.param.type.isMarkedNullable) {
                        args[binding.param] = null
                    }
                    continue
                }

                val converted = convertValue(rawValue, binding.param.type)
                if (converted != null || binding.param.type.isMarkedNullable) {
                    args[binding.param] = converted
                }
            }
            return constructor.callBy(args)
        }

        private fun convertValue(rawValue: Any, targetType: KType): Any? {
            val classifier = targetType.classifier as? KClass<*> ?: return rawValue

            return when {
                classifier.isInstance(rawValue) -> {
                    if (classifier == List::class && rawValue is List<*>) {
                        val elementType = targetType.arguments.firstOrNull()?.type
                        if (elementType != null) {
                            rawValue.map { item -> item?.let { convertValue(it, elementType) } }
                        } else {
                            rawValue
                        }
                    } else {
                        rawValue
                    }
                }
                classifier == String::class -> when (rawValue) {
                    is ObjectId -> rawValue.toHexString()
                    else -> rawValue.toString()
                }
                classifier == ObjectId::class -> when (rawValue) {
                    is String -> if (ObjectId.isValid(rawValue)) ObjectId(rawValue) else null
                    else -> null
                }
                classifier == Int::class -> when (rawValue) {
                    is Number -> rawValue.toInt()
                    is String -> rawValue.toIntOrNull()
                    else -> null
                }
                classifier == Long::class -> when (rawValue) {
                    is Number -> rawValue.toLong()
                    is String -> rawValue.toLongOrNull()
                    else -> null
                }
                classifier == Double::class -> when (rawValue) {
                    is Number -> rawValue.toDouble()
                    is String -> rawValue.toDoubleOrNull()
                    else -> null
                }
                classifier == Boolean::class -> when (rawValue) {
                    is Boolean -> rawValue
                    is String -> rawValue.toBooleanStrictOrNull()
                    else -> null
                }
                classifier.isData && rawValue is Document -> {
                    @Suppress("UNCHECKED_CAST")
                    val nestedCodec = registry.get(classifier.java as Class<Any>)
                    if (nestedCodec is KotlinDataClassCodec<Any>) {
                        nestedCodec.fromDocument(rawValue)
                    } else {
                        nestedCodec.decode(
                            BsonDocumentReader(rawValue.toBsonDocument()),
                            DecoderContext.builder().build()
                        )
                    }
                }
                else -> rawValue
            }
        }
    }
}
