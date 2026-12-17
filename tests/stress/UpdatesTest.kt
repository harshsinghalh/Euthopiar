package com.euthopiar.desktop

import java.nio.file.Files
import java.security.MessageDigest
import java.util.HexFormat
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class UpdatesTest {
    private val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest("test".encodeToByteArray()))
    private fun release(tag: String, name: String, checksum: String = hash, preview: Boolean = false) =
        """{"tag_name":"$tag","draft":false,"prerelease":$preview,"assets":[{"state":"uploaded","name":"$name","digest":"sha256:$checksum"}]}"""

    @Test fun selectStableTargetAndVerifyWithoutExecution() = runBlocking {
        val name = "Euthopiar-1.10.2-arm64.msi"
        val document = listOf(release("v2.0.0", "Euthopiar-2.apk"),
            release("v2.0.0", "Euthopiar-x64.msi"), release("v3.0.0", name, preview = true),
            release("v1.10.1", "Euthopiar-arm64.zip"), release("desktop-v1.10.2", name),
            release("../bad", name)).joinToString(",", "[", "]")
        val next = assertNotNull(latestDesktopRelease(document, Platform.Windows, "aarch64"))
        assertEquals("desktop-v1.10.2", next.tag)
        assertEquals("github.com", next.page.host)
        assertNull(latestDesktopRelease(document, Platform.Linux, "aarch64"))
        val folder = Files.createTempDirectory("update ")
        try {
            val file = Files.writeString(folder.resolve(name), "test")
            assertTrue(next.verify(file))
            assertFalse(next.verify(Files.writeString(file, "changed")))
            assertFalse(next.verify(Files.writeString(folder.resolve("different.msi"), "test")))
        } finally {
            assertTrue(folder.toFile().deleteRecursively())
        }
    }

    @Test fun rejectBadDigestsAndDowngrades() {
        val name = "euthopiar_amd64.deb"
        assertFailsWith<IllegalArgumentException> {
            latestDesktopRelease("[${release("v1.9.3", name, "bad")}]", Platform.Linux, "amd64")
        }
        assertNull(latestDesktopRelease("[${release("v1.9.1", name)}]", Platform.Linux, "amd64"))
    }
}
