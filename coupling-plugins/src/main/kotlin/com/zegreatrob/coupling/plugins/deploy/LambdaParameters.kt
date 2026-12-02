package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper

internal fun lambdaParameters(
    declarations: String,
    stageConfiguration: String,
    stage: String,
    environment: (String) -> String?,
    parameterStore: (String) -> String?,
): Map<String, String> {
    val json = ObjectMapper()
    val configuration = json.readTree(stageConfiguration)
    return json.readTree(declarations).properties().associate { (key, sources) ->
        val readers = sources.map { source ->
            val (type, value) = source.properties().single()
            val argument = value.asText()
            when (type) {
                "config" -> { -> configuration.get(argument)?.takeUnless { it.isNull }?.asText() }
                "env" -> { -> environment(argument) }
                "ssm" -> { -> parameterStore(argument.replace("{stage}", stage)) }
                "literal" -> { -> argument }
                "stage" -> { -> stage }
                else -> error("Unsupported configuration source for $key")
            }
        }
        key to (readers.firstNotNullOfOrNull { read -> read() } ?: error("No value configured for $key"))
    }
}
