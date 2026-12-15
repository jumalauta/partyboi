package party.jml.partyboi.form

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import arrow.core.toNonEmptyListOrNull
import io.ktor.http.content.*
import kotlinx.html.InputType
import party.jml.partyboi.data.*
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.validation.Validateable
import kotlin.reflect.KClass
import kotlin.reflect.full.memberProperties

class Form<T : Validateable<T>>(
    val kclass: KClass<T>,
    val data: T,
    val initial: Boolean = true,
    val accumulatedValidationErrors: List<ValidationError.Message> = emptyList(),
    val error: AppError? = null,
    val descriptionOverrides: Map<String, String> = emptyMap(),
    /** What the user typed in fields it couldn't be read from, such as letters in a number, to show it back. */
    val typed: Map<String, String> = emptyMap(),
) {
    val schema = Schema(kclass)

    /** The data, or why it can't be used: a value that couldn't be read is refused with the rest. */
    fun validated(): Either<ValidationError, T> {
        val unreadable = accumulatedValidationErrors.filter { it.target in typed }
        return unreadable.toNonEmptyListOrNull()?.let { refused ->
            data.validate(kclass).fold({ ValidationError((refused + it.errors).toNonEmptyListOrNull()!!) }, { ValidationError(refused) }).left()
        } ?: data.validate(kclass)
    }

    val errors: List<ValidationError.Message> by lazy {
        if (initial) {
            accumulatedValidationErrors
        } else {
            data.validate(kclass).fold(
                { (accumulatedValidationErrors + it.errors).distinct() },
                { accumulatedValidationErrors }
            )
        }
    }

    fun forEach(block: (FieldData) -> Unit) {
        schema.properties.forEach { prop ->
            val meta = prop.meta
            val suggestedValues = data.suggestedValues()
            if (meta.isDefined() && meta.presentation != FieldPresentation.custom) {
                val value = kclass.memberProperties.find { it.name == prop.name }?.get(data)
                // One message for each field, the first: what to fix first. The rest show once it is fixed.
                val error = errors.firstOrNull { it.target == prop.name }?.message

                block(
                    FieldData(
                        label = meta.label ?: prop.name.toLabel(),
                        key = prop.name,
                        value = typed[prop.name] ?: prop.serialize(value),
                        error = error,
                        type = prop.getInputType(),
                        presentation = meta.presentation ?: FieldPresentation.normal,
                        description = descriptionOverrides[prop.name] ?: meta.description.nonEmptyStringOrNull(),
                        suggestedValue = suggestedValues[prop.name],
                    )
                )
            }
        }
    }

    /** One field by its name, a custom one too, for a form that lays out some fields itself. */
    fun field(key: String, label: String, description: String? = null): FieldData {
        val prop = schema.properties.first { it.name == key }
        val value = kclass.memberProperties.find { it.name == key }?.get(data)
        return FieldData(
            label = label,
            key = key,
            value = typed[key] ?: prop.serialize(value),
            error = errors.firstOrNull { it.target == key }?.message,
            type = prop.getInputType(),
            presentation = FieldPresentation.normal,
            description = description,
        )
    }

    /** The first error of a field, by its name. */
    fun errorOf(key: String): String? = errors.firstOrNull { it.target == key }?.message

    fun with(error: AppError): Form<T> {
        val errors = accumulatedValidationErrors + when (error) {
            is ValidationError -> error.errors
            else -> emptyList()
        }
        val uniqueErrors = errors.distinct()
        return Form(kclass, data, initial, uniqueErrors, if (error is ValidationError) null else error, descriptionOverrides, typed)
    }

    fun mapError(f: (AppError) -> AppError) = when (error) {
        null -> this
        else -> Form(kclass, data, initial, accumulatedValidationErrors, f(error), descriptionOverrides, typed)
    }

    fun withFieldDescription(name: String, description: String): Form<T> =
        Form(kclass, data, initial, accumulatedValidationErrors, error, descriptionOverrides + (name to description), typed)

    data class FieldData(
        val label: String,
        val key: String,
        val value: String,
        val error: String?,
        val type: InputType,
        val presentation: FieldPresentation,
        val description: String?,
        val suggestedValue: String? = null,
    )

    companion object {
        inline fun <reified T : Validateable<T>> of(obj: T): Form<T> = Form(T::class, obj)

        suspend inline fun <reified T : Validateable<T>> fromParameters(parameters: MultiPartData): AppResult<Form<T>> =
            try {
                val schema = Schema(T::class)
                val (strings, files) = parameters.collect()

                // Letters in a number are said beside the field, as any other mistake, and the form isn't used.
                val unreadable = mutableListOf<ValidationError.Message>()
                val typed = mutableMapOf<String, String>()
                val data = schema.constructWith {
                    val values = strings[name] ?: emptyList()
                    try {
                        parse(values, files[name] ?: emptyList())
                    } catch (e: NumberFormatException) {
                        val text = values.firstOrNull { it.toIntOrNull() == null }.orEmpty()
                        unreadable += ValidationError.Message(name, "Write a whole number", text)
                        typed[name] = text
                        if (optional) null else defaultValue
                    }
                } as T

                Form(T::class, data, accumulatedValidationErrors = unreadable, typed = typed).right()
            } catch (e: Exception) {
                FormError(e.message ?: e.toString()).left()
            }
    }
}

enum class FieldPresentation {
    normal,
    hidden,
    large,
    monospace,
    secret,
    email,
    url,
    custom,
}

