package com.zegreatrob.coupling.cli

import javax.net.ssl.SSLContext
import kotlin.system.exitProcess

private const val HYBRID_TLS_GROUP = "X25519MLKEM768"

actual fun requireSupportedRuntime() {
    unsupportedRuntimeMessage(
        javaVersion = Runtime.version().toString(),
        tlsNamedGroups = SSLContext.getDefault().defaultSSLParameters.namedGroups.toList(),
    )?.let { message ->
        System.err.println(message)
        exitProcess(1)
    }
}

fun unsupportedRuntimeMessage(javaVersion: String, tlsNamedGroups: List<String>): String? = if (HYBRID_TLS_GROUP in tlsNamedGroups) {
    null
} else {
    "The Coupling JVM CLI requires a Java runtime whose TLS offers post-quantum $HYBRID_TLS_GROUP, " +
        "but Java $javaVersion does not. Use a current Java 25 LTS update or newer, " +
        "or use the npm CLI (@continuous-excellence/coupling-cli)."
}
