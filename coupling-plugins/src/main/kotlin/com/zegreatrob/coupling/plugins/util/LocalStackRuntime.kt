package com.zegreatrob.coupling.plugins.util

import org.gradle.api.attributes.Attribute

val localStackRuntimeAttribute: Attribute<String> = Attribute.of("com.zegreatrob.local-stack-runtime", String::class.java)
