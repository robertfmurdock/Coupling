package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import java.util.HexFormat
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal fun withLambdaConfigurationIdentity(template: String, environment: Map<String, String>): String {
    val json = ObjectMapper()
    val versionIds = json.readTree(template).required("Resources").properties()
        .filter { (_, resource) -> resource.path("Type").asText() == "AWS::Lambda::Version" }
        .map { it.key }
    if (versionIds.isEmpty()) return template

    // A keyed digest allows a retry to identify the same inputs without exposing a hash of individual secrets.
    val keyName = "SECRET_SIGNING_SECRET"
    val key = environment[keyName].orEmpty()
    check(key.isNotEmpty()) { "A signing secret is required to identify the Lambda configuration." }
    val hmac = Mac.getInstance("HmacSHA256")
    hmac.init(SecretKeySpec(key.toByteArray(), hmac.algorithm))
    val configuration = environment.toSortedMap() - keyName
    val suffix = HexFormat.of().formatHex(hmac.doFinal(json.writeValueAsBytes(configuration)))
    return versionIds.fold(template) { rendered, id -> rendered.replace("\"$id\"", "\"$id$suffix\"") }
}

internal fun prunableLambdaVersions(published: List<String>, protectedVersions: Set<String>): List<String> = published.mapNotNull(String::toLongOrNull)
    .filter { it > 0 }
    .sortedDescending()
    .drop(11) // Serverless prunes to ten before publishing the next version.
    .map(Long::toString)
    .filterNot(protectedVersions::contains)
