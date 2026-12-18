package party.jml.partyboi.validation

import arrow.core.*
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.data.emailAddressProblem
import party.jml.partyboi.data.isValidUri
import party.jml.partyboi.data.toLabel
import party.jml.partyboi.form.Field
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.FileUpload
import java.net.URI
import kotlin.reflect.KClass
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor

object ValidationAnnotations {
    fun validate(kclass: KClass<*>, data: Any): List<ValidationError.Message> {
        return kclass.primaryConstructor!!.parameters.flatMap { param ->
            param.annotations.toNonEmptyListOrNone().map { annotations ->
                kclass.memberProperties
                    .find { it.name == param.name }
                    ?.let { prop ->
                        validate(
                            name = param.name!!,
                            value = prop.getter.call(data),
                            annotations = annotations,
                            label = annotations.firstNotNullOfOrNull { (it as? Field)?.label ?: (it as? Label)?.text }
                                ?: param.name!!.toLabel(),
                        )
                    } ?: emptyList()
            }.toList().flatten()
        }
    }

    /**
     * The errors of one field. Each message names the field by its [label] and says what to do, so it reads the
     * same beside the field and in the form's error summary, where several fields' messages are listed together.
     */
    fun validate(
        name: String,
        value: Any?,
        annotations: NonEmptyList<Annotation>,
        label: String = name.toLabel(),
    ): List<ValidationError.Message> {
        // The label inside a sentence: "User name" becomes "user name", an abbreviation such as "URL" stays as it is
        val noun = if (label.length > 1 && label[1].isUpperCase()) label else label.replaceFirstChar { it.lowercase() }

        fun error(message: String) = Some(ValidationError.Message(name, message, value.toString()))

        fun check(message: String, isValid: () -> Boolean): Option<ValidationError.Message> =
            if (isValid()) None else error(message)

        fun checkString(message: String, isValid: (String) -> Boolean): Option<ValidationError.Message> =
            when (value) {
                is String -> check(message, { isValid(value) })
                is FileUpload -> check(message, { isValid(value.name) })
                is URI -> check(message, { isValid(value.toString()) })
                else -> error("Not a string")
            }

        return annotations.toList().flatMap { annotation ->
            when (annotation) {
                is NotEmpty -> checkString(if (value is FileUpload) "Choose $noun" else "Enter $noun") { it.isNotEmpty() }
                is MinLength -> checkString("$label needs at least ${annotation.min} characters") { it.length >= annotation.min }
                is EmptyOrMinLength -> checkString("$label needs at least ${annotation.min} characters") { it.isEmpty() || it.length >= annotation.min }
                is MaxLength -> checkString("$label can have at most ${annotation.max} characters") { it.length <= annotation.max }
                is Min -> check("$label must be ${annotation.min} or more") { value as Int >= annotation.min }
                is Max -> check("$label must be ${annotation.max} or less") { value as Int <= annotation.max }
                is EmailAddress -> when (value) {
                    is String -> value.takeIf { it.isNotEmpty() }?.emailAddressProblem()?.let { error(it) } ?: None
                    else -> error("Not a string")
                }
                is ValidURI -> checkString("Enter an address like https://example.com") { it.isEmpty() || it.isValidUri() }
                else -> None
            }.toList()
        }
    }
}

annotation class NotEmpty()
annotation class MinLength(val min: Int)
annotation class EmptyOrMinLength(val min: Int)
annotation class MaxLength(val max: Int)
annotation class Min(val min: Int)
annotation class Max(val max: Int)
annotation class EmailAddress()
annotation class ValidURI()