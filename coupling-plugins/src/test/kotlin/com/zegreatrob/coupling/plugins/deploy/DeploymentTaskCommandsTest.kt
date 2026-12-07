package com.zegreatrob.coupling.plugins.deploy

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class DeploymentTaskCommandsTest {
    @Test
    fun `builds an S3 sync command`() {
        assertEquals(
            listOf(
                "aws",
                "s3",
                "sync",
                "/tmp/coupling-cli",
                "s3://assets.zegreatrob.com/coupling-cli/1.2.3",
            ),
            s3SyncCommand(File("/tmp/coupling-cli"), "s3://assets.zegreatrob.com/coupling-cli/1.2.3"),
        )
    }

    @Test
    fun `builds the client S3 sync command`() {
        assertEquals(
            listOf(
                "aws",
                "s3",
                "sync",
                "/tmp/coupling-client",
                "s3://assets.zegreatrob.com/coupling/1.2.3",
            ),
            s3SyncCommand(File("/tmp/coupling-client"), "s3://assets.zegreatrob.com/coupling/1.2.3"),
        )
    }
}
