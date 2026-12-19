package party.jml.partyboi.form

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.html.InputType
import party.jml.partyboi.data.UUIDv7
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.system.parseLocalDateTime
import party.jml.partyboi.system.toLocalIsoString
import io.ktor.util.logging.*
import java.net.URI
import java.util.*
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.primaryConstructor

private val log = KtorSimpleLogger("party.jml.partyboi.form.Schema")

data class Schema(
    val kclass: KClass<*>,
) {
    private val ctor = kclass.primaryConstructor ?: throw NotImplementedError("No primary constructor")

    val properties: List<Property> by lazy {
        ctor.parameters.mapNotNull { param ->
            param.name?.let { name ->
                val meta = param.annotations.fold(
                    PropertyMeta()
                ) { meta, annotation ->
                    when (annotation) {
                        is Field -> meta.copy(
                            label = annotation.label,
                            description = annotation.description,
                            presentation = annotation.presentation
                        )

                        is Label -> meta.copy(label = annotation.text)
                        is Description -> meta.copy(description = annotation.text)
                        is Presentation -> meta.copy(presentation = annotation.presentation)
                        is Hidden -> meta.copy(presentation = FieldPresentation.hidden)
                        is Large -> meta.copy(presentation = FieldPresentation.large)
                        is Custom -> meta.copy(presentation = FieldPresentation.custom)
                        is PropertyName -> meta.copy(name = annotation.name)
                        else -> meta
                    }
                }

                Property.formValueToProperty(
                    type = param.type,
                    meta = meta,
                    name = meta.name ?: name,
                )
            }
        }
    }

    fun constructWith(getValue: Property.() -> Any?): Any {
        val args = properties.map { getValue(it) }.toTypedArray()
        return try {
            ctor.call(*args)
        } catch (e: Throwable) {
            log.error("Could not construct $ctor with args ${args.toList()}", e)
            throw e
        }
    }
}

data class PropertyMeta(
    val name: String? = null,
    val label: String? = null,
    val description: String? = null,
    val presentation: FieldPresentation? = null,
) {
    fun isDefined(): Boolean = !isEmpty()
    fun isEmpty(): Boolean = label == null && description == null && presentation == null
}

sealed interface Property {
    val name: String
    val optional: Boolean
    val defaultValue: Any
    val defaultInputType: InputType
    val meta: PropertyMeta

    fun serialize(value: Any?): String = value.toString()
    fun parse(values: List<String>, files: List<FileUpload>) =
        parseFormValue(values, files) ?: if (optional) null else defaultValue

    fun parseFormValue(values: List<String>, files: List<FileUpload>): Any?

    fun getInputType() = when (meta.presentation) {
        FieldPresentation.hidden -> InputType.hidden
        FieldPresentation.secret -> InputType.password
        FieldPresentation.email -> InputType.email
        FieldPresentation.url -> InputType.url
        else -> defaultInputType
    }

    companion object {
        fun formValueToProperty(type: KType, meta: PropertyMeta, name: String): Property? {
            val optional = type.isMarkedNullable
            return when (type.classifier) {
                String::class -> TextProp(name, optional, meta)
                Int::class -> IntProp(name, optional, meta)
                UUID::class -> UUIDProp(name, optional, meta)
                Boolean::class -> BooleanProp(name, optional, meta)
                Instant::class -> InstantProp(name, optional, meta)
                LocalDate::class -> LocalDateProp(name, optional, meta)
                FileUpload::class -> FileUploadProp(name, optional, meta)
                TimeZone::class -> TimeZoneProp(name, optional, meta)
                List::class -> type.arguments.first().type?.let {
                    formValueToProperty(it, meta, name)
                        ?.let { ListProp(it, optional) }
                }

                URI::class -> UriProp(name, optional, meta)

                else -> {
                    (type.classifier as? KClass<*>)?.let { classifier ->
                        classifier.enumValues()?.let { values ->
                            if (values.isNotEmpty()) {
                                EnumProp(name, optional, classifier, meta)
                            } else null
                        }
                    } ?: TODO("Unsupported type $type")
                }
            }
        }
    }
}

sealed interface SelectProperty : Property {
    val options: List<Pair<String, String>>
}

abstract class WrapperProperty(val property: Property) : Property {
    override val name: String = property.name
    override val defaultInputType: InputType = property.defaultInputType
    override val meta: PropertyMeta = property.meta

    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,

        ): Any? =
        wrap(values.map { property.parseFormValue(listOf(it), files) })

    abstract fun wrap(values: List<Any?>): Any?
}

data class TextProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : Property {
    override val defaultValue = ""
    override val defaultInputType: InputType = InputType.text
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,
    ): String? =
        values.firstOrNull()
}

data class IntProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : Property {
    override val defaultValue = 0
    override val defaultInputType: InputType = InputType.number
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,
    ): Int? =
        // An optional number left empty is none. Anything else that isn't a number throws, and the form says so.
        values.firstOrNull()?.trim()?.let { if (it.isEmpty() && optional) null else it.toInt() }
}

data class UUIDProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : Property {
    override val defaultValue = UUIDv7.Empty
    override val defaultInputType: InputType = InputType.text

    // An optional id left empty, such as a list's "none", is none
    override fun serialize(value: Any?): String = value?.toString() ?: ""

    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,
    ): UUID? =
        values.firstOrNull()?.trim()?.let { if (it.isEmpty() && optional) null else UUID.fromString(it) }
}

data class BooleanProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : Property {
    override val defaultValue = false
    override val defaultInputType: InputType = InputType.checkBox
    override fun serialize(value: Any?): String = if (value is Boolean && value) "on" else ""
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,

        ): Boolean? = when (val value = values.firstOrNull()) {
        "true" -> true
        "false" -> false
        "none" -> null
        else -> value?.isNotEmpty() ?: false
    }
}

data class InstantProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : Property {
    override val defaultValue = TimeService.now()
    override val defaultInputType: InputType = InputType.dateTime
    override fun serialize(value: Any?): String =
        when (value) {
            null -> ""
            is Instant -> value.toLocalIsoString()
            else -> TODO("Only Instant supported for datetime values. Unsupported type: $name $value")
        }

    // Accepts either a single combined "yyyy-MM-ddTHH:mm:ss" value (a datetime input
    // or the JSON APIs), or a day + time-of-day pair submitted as two inputs sharing
    // this field's name (the day dropdown and time picker on the event forms).
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,
    ): Any? {
        val nonBlank = values.filter { it.isNotBlank() }
        nonBlank.firstOrNull { it.contains('T') }?.let { return parseLocalDateTime(it) }
        val date = nonBlank.firstOrNull { it.matches(DATE_PATTERN) }
        val time = nonBlank.firstOrNull { it.matches(TIME_PATTERN) }
        return if (date != null && time != null) {
            val withSeconds = if (time.count { it == ':' } == 1) "$time:00" else time
            parseLocalDateTime("${date}T$withSeconds")
        } else null
    }

    companion object {
        private val DATE_PATTERN = Regex("""\d{4}-\d{2}-\d{2}""")
        private val TIME_PATTERN = Regex("""\d{2}:\d{2}(:\d{2})?""")
    }
}

data class LocalDateProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : Property {
    override val defaultValue: Any get() = TimeService.now().toLocalDateTime(TimeService.timeZone()).date
    override val defaultInputType: InputType = InputType.date
    override fun serialize(value: Any?): String = (value as? LocalDate)?.toString() ?: ""
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,
    ): Any? =
        values.firstOrNull()?.takeIf { it.isNotBlank() }?.let(LocalDate::parse)
}

data class FileUploadProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : Property {
    override val defaultValue = FileUpload.Empty
    override val defaultInputType: InputType = InputType.file
    override fun serialize(value: Any?): String = ""
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,
    ): Any? = files.firstOrNull()
}

data class EnumProp(
    override val name: String,
    override val optional: Boolean,
    val type: KClass<*>,
    override val meta: PropertyMeta,
) : SelectProperty {
    override val defaultValue = type.enumValues()!!.first()
    override val defaultInputType: InputType = InputType.text
    override val options: List<Pair<String, String>> = type.enumValues()?.map { it.name to it.name } ?: emptyList()

    override fun serialize(value: Any?): String = (value as? Enum<*>)?.name ?: ""
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,

        ): Enum<*>? =
        values.firstOrNull()?.let { name ->
            type.enumValues()?.firstOrNull { it.name == name }
        }
}

data class TimeZoneProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : SelectProperty {
    override val defaultValue = TimeService.timeZone()
    override val defaultInputType: InputType = InputType.text
    override val options = TimeZone.availableZoneIds.toList().map { it to it }

    override fun serialize(value: Any?): String = (value as? TimeZone)?.id ?: ""
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,

        ): TimeZone? =
        values.firstOrNull()?.let { TimeZone.of(it) }
}

class ListProp(
    property: Property,
    override val optional: Boolean,
) : WrapperProperty(property) {
    override val defaultValue = emptyList<Any>()
    override fun wrap(values: List<Any?>): Any? = values
}

data class UriProp(
    override val name: String,
    override val optional: Boolean,
    override val meta: PropertyMeta,
) : Property {
    override val defaultValue = ""
    override val defaultInputType: InputType = InputType.url
    override fun parseFormValue(
        values: List<String>,
        files: List<FileUpload>,
    ): URI? =
        values.firstOrNull()?.let { URI.create(it) }
}


fun KClass<*>.enumValues(): List<Enum<*>>? =
    if (this.java.isEnum) {
        this.java.enumConstants.map { it as Enum<*> }
    } else {
        null
    }
