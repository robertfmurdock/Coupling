package com.zegreatrob.coupling.plugins.util

import com.fasterxml.jackson.databind.ObjectMapper
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import javax.inject.Inject

abstract class AwsSsmParameterValueSource : ValueSource<String, AwsSsmParameterValueSource.Parameters> {
    interface Parameters : ValueSourceParameters {
        val parameterName: Property<String>
    }

    @get:Inject
    abstract val execOperations: ExecOperations

    override fun obtain(): String {
        val name = parameters.parameterName.get()
        val output = ByteArrayOutputStream()
        val result = execOperations.exec {
            commandLine("aws", "ssm", "get-parameters", "--names", name, "--with-decryption")
            standardOutput = output
            isIgnoreExitValue = true
        }
        check(result.exitValue == 0) {
            "Unable to read AWS SSM parameter $name. Check AWS credentials and parameter access."
        }
        return awsSsmParameterFrom(output.toString(Charsets.UTF_8), name)
    }
}

fun ProviderFactory.fetchAwsSsmParameter(name: String): Provider<String> = of(AwsSsmParameterValueSource::class.java) { parameters.parameterName.set(name) }

internal fun awsSsmParameterFrom(response: String, name: String): String {
    val value = awsParameterValuesFrom(response)[name]
    check(!value.isNullOrBlank()) { "AWS SSM parameter is unavailable: $name." }
    return value
}

private fun awsParameterValuesFrom(response: String): Map<String, String> = runCatching {
    ObjectMapper().readTree(response)
        .path("Parameters")
        .associate { parameter -> parameter.path("Name").asText() to parameter.path("Value").asText() }
}.getOrElse { error ->
    throw IllegalStateException("AWS SSM returned an invalid response.", error)
}
