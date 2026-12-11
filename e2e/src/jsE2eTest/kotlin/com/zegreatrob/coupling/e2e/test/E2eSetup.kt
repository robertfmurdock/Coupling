package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.party.DeletePartyCommand
import com.zegreatrob.coupling.action.party.fire
import com.zegreatrob.coupling.e2e.gql.PartyListQuery
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.mapper.toDomain
import com.zegreatrob.coupling.testlogging.withTestDiagnostics
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.async.TestTemplate
import com.zegreatrob.testmints.async.asyncTestTemplate
import com.zegreatrob.wrapper.wdio.WebdriverBrowser
import kotlinx.coroutines.await
import kotlin.js.Promise
import kotlin.js.json

val e2eSetup: TestTemplate<ActionCannon<CouplingSdkDispatcher>> by lazy {
    asyncTestTemplate(beforeAll = {
        withTestIdentity(suite = "e2e.beforeAll", test = "bootstrap", testId = "e2e-beforeAll") {
            withBootstrapDiagnostics {
                installExecuteAsyncCompatibilityShim()
                CouplingLogin.sdk.await().apply {
                    fire(GqlQuery(PartyListQuery()))
                        ?.partyList
                        ?.map { it.partyDetails.toDomain() }
                        ?.map(PartyDetails::id)
                        ?.map { DeletePartyCommand(it) }
                        ?.forEach { fire(it) }

                    WebdriverBrowser.setUrl("")
                    js("browser.execute(function(ignore) {window.sessionStorage.setItem('animationDisabled', true); window.sessionStorage.setItem('thirdPartyAvatarsDisabled', true)}, undefined)")
                        .unsafeCast<Promise<Unit>>()
                        .await()

                    TestLogin.login()
                }
            }
        }
    }).extend { context, test ->
        withE2eTestLifecycle { test(context) }
    }
}

/** Records the test lifecycle and identity for the JSONL test log and applies the browser log policy. */
internal suspend fun withE2eTestLifecycle(test: suspend () -> Unit) {
    val syntheticTestIndex = nextSyntheticTestIndex()
    withTestIdentity(
        suite = "e2e.synthetic",
        test = "spec-$syntheticTestIndex",
        testId = "e2e-synthetic-$syntheticTestIndex",
    ) {
        val startMillis = nowMillis()
        appendTestLifecycleToTestLog(type = "TestStart")
        E2eJsonlTestMintsReporter.emitSetupStart()
        E2eJsonlTestMintsReporter.emitTestStart()
        var failed = false
        try {
            withTestDiagnostics({ checkLogs() }) { test() }
        } catch (t: Throwable) {
            failed = true
            throw t
        } finally {
            E2eJsonlTestMintsReporter.emitTestFinish()
            appendTestLifecycleToTestLog(
                type = "TestEnd",
                status = if (failed) "FAILED" else "PASSED",
                durationMs = nowMillis() - startMillis,
            )
        }
    }
}

private var signedInRunReady = false
private var signedInPageNeedsReset = false

internal fun invalidateSignedInRun() {
    signedInRunReady = false
}

/** Runs a shared scenario with per-test diagnostics and a reusable signed-in page. */
internal suspend fun withSignedInE2eTest(test: suspend () -> Unit) = withE2eTestLifecycle {
    if (!signedInRunReady) {
        WebdriverBrowser.setUrl("")
        js(
            """
                browser.execute(function() {
                    sessionStorage.setItem('animationDisabled', 'true');
                    sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
                });
            """,
        ).unsafeCast<Promise<Unit>>().await()
        TestLogin.login()
        signedInRunReady = true
        signedInPageNeedsReset = false
    }
    if (signedInPageNeedsReset) {
        WebdriverBrowser.setLocation("/parties/")
        signedInPageNeedsReset = false
    }
    try {
        test()
    } catch (failure: Throwable) {
        signedInPageNeedsReset = true
        throw failure
    }
    WebdriverBrowser.setLocation("/parties/")
}

private fun installExecuteAsyncCompatibilityShim() {
    js(
        """
        if (typeof browser.executeAsync !== 'function') {
            browser.executeAsync = function(script) {
                var scriptArguments = Array.prototype.slice.call(arguments, 1);
                return browser.execute(
                    function(scriptSource, argumentsForScript) {
                        var callbackScript = Function('return (' + scriptSource + ')')();
                        return new Promise(function(resolve, reject) {
                            try {
                                callbackScript.apply(null, argumentsForScript.concat(resolve));
                            } catch (error) {
                                reject(error);
                            }
                        });
                    },
                    script.toString(),
                    scriptArguments,
                );
            };
        }
        """,
    )
}

private fun nowMillis(): Double = (js("Date.now()") as Number).toDouble()

private suspend fun <T> withTestIdentity(
    suite: String,
    test: String,
    testId: String?,
    block: suspend () -> T,
): T {
    val globalThis = js("globalThis")
    val previous = globalThis.__couplingCurrentTest
    val process = js("typeof process !== 'undefined' ? process : null")
    val previousSuite = process?.env?.COUPLING_CURRENT_TEST_SUITE
    val previousTest = process?.env?.COUPLING_CURRENT_TEST_NAME
    val previousTestId = process?.env?.COUPLING_CURRENT_TEST_ID
    globalThis.__couplingCurrentTest = json(
        "suite" to suite,
        "test" to test,
        "testId" to testId,
    )
    if (process != null) {
        setProcessEnv(process, "COUPLING_CURRENT_TEST_SUITE", suite)
        setProcessEnv(process, "COUPLING_CURRENT_TEST_NAME", test)
        setProcessEnv(process, "COUPLING_CURRENT_TEST_ID", testId)
    }
    return try {
        block()
    } finally {
        globalThis.__couplingCurrentTest = previous
        if (process != null) {
            setProcessEnv(process, "COUPLING_CURRENT_TEST_SUITE", previousSuite as? String)
            setProcessEnv(process, "COUPLING_CURRENT_TEST_NAME", previousTest as? String)
            setProcessEnv(process, "COUPLING_CURRENT_TEST_ID", previousTestId as? String)
        }
    }
}

private fun nextSyntheticTestIndex(): Int {
    val globalThis = js("globalThis")
    val current = (globalThis.__couplingSyntheticTestCounter as? Number)?.toInt() ?: 0
    val next = current + 1
    globalThis.__couplingSyntheticTestCounter = next
    return next
}

private fun setProcessEnv(process: dynamic, name: String, value: String?) {
    when {
        value != null -> process.env[name] = value
        name == "COUPLING_CURRENT_TEST_SUITE" -> js("delete process.env.COUPLING_CURRENT_TEST_SUITE")
        name == "COUPLING_CURRENT_TEST_NAME" -> js("delete process.env.COUPLING_CURRENT_TEST_NAME")
        name == "COUPLING_CURRENT_TEST_ID" -> js("delete process.env.COUPLING_CURRENT_TEST_ID")
    }
}
