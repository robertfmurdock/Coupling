package com.zegreatrob.coupling.plugins.deploy

import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

internal fun verifyEndpoints(template: File, ids: Map<String, String>, aws: (List<String>) -> String) {
    val resources = json(template.readText())["Resources"] as Map<*, *>
    check(resources.keys == ids.keys)
    resources.forEach { (key, resource) ->
        val id = when (key) {
            "RestRoot" -> "${ids.getValue("RestDomain")}|(none)"
            "SocketRoot" -> "${ids.getValue("SocketRoot")}|${ids.getValue("SocketDomain")}"
            else -> ids.getValue(key as String)
        }
        val type = (resource as Map<*, *>)["Type"] as String
        val response = json(aws(listOf("cloudcontrol", "get-resource", "--type-name", type, "--identifier", id)))
        val record = response["ResourceDescription"] as Map<*, *>
        val properties = json(record["Properties"] as String)
        verifySetting("$key", resource["Properties"], properties, ids)
        when (key) {
            "RestRoot" -> check(properties["BasePath"] == "" && properties["Stage"] == template.nameWithoutExtension)
            "SocketRoot" -> check(properties["ApiMappingKey"] == "" && properties["Stage"] == template.nameWithoutExtension)
        }
    }
}

internal fun verifySetting(path: String, expected: Any?, actual: Any?, ids: Map<String, String>) {
    when {
        expected is Map<*, *> && expected.keys == setOf("Ref") ->
            verifySetting(path, ids.getValue(expected["Ref"] as String), actual, ids)
        expected is Map<*, *> -> expected.forEach { (key, value) ->
            verifySetting("$path.$key", value, (actual as Map<*, *>)[key], ids)
        }
        expected is List<*> -> {
            check(actual is List<*> && actual.size == expected.size) { "$path count differs" }
            expected.forEachIndexed { index, item -> verifySetting("$path[$index]", item, actual[index], ids) }
        }
        else -> check(expected == actual) { "$path expected $expected but found $actual" }
    }
}

internal fun verifyHealth(domain: String) {
    val request = HttpRequest.newBuilder(URI("https://$domain/api/health")).timeout(Duration.ofSeconds(30)).build()
    val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding())
    check(response.statusCode() == 200) { "$domain health returned ${response.statusCode()}" }
}
