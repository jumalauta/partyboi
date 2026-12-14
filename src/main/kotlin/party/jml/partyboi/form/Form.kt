package party.jml.partyboi.form

import arrow.core.left
import arrow.core.right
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
) {
    val schema = Schema(kclass)

    fun validated() = data.validate(kclass)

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
                        value = prop.serialize(value),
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

    fun with(error: AppError): Form<T> {
        val errors = accumulatedValidationErrors + when (error) {
            is ValidationError -> error.errors
            else -> emptyList()
        }
        val uniqueErrors = errors.distinct()
        return Form(kclass, data, initial, uniqueErrors, if (error is ValidationError) null else error, descriptionOverrides)
    }

    fun mapError(f: (AppError) -> AppError) = when (error) {
        null -> this
        else -> Form(kclass, data, initial, accumulatedValidationErrors, f(error), descriptionOverrides)
    }

    fun withFieldDescription(name: String, description: String): Form<T> =
        Form(kclass, data, initial, accumulatedValidationErrors, error, descriptionOverrides + (name to description))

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

                val data = schema.constructWith {
                    parse(
                        strings[name] ?: emptyList(),
                        files[name] ?: emptyList(),
                    )
                } as T

                of(data).right()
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

