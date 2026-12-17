package com.euthopiar.desktop

import com.sun.jna.platform.win32.Crypt32Util
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.concurrent.FutureTask
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

interface Vault {
    fun get(): String?
    fun save(value: String)
}

private val random = SecureRandom()
internal fun nonce(size: Int) = ByteArray(size).also(random::nextBytes)

internal fun atomicSecret(path: Path, bytes: ByteArray, limit: Int = 1_048_576) {
    require(bytes.size in 1..limit) { "Encrypted vault exceeds safe read limit" }
    val attributes = if (path.fileSystem.supportedFileAttributeViews().contains("posix")) {
        arrayOf(PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
    } else emptyArray()
    val tmp = Files.createTempFile(path.parent, ".vault", ".tmp", *attributes)
    try {
        java.nio.channels.FileChannel.open(tmp, java.nio.file.StandardOpenOption.WRITE).use { channel ->
            val data = java.nio.ByteBuffer.wrap(bytes)
            while (data.hasRemaining()) channel.write(data)
            channel.force(true)
        }
        Files.move(tmp, path, ATOMIC_MOVE, REPLACE_EXISTING)
    } finally {
        Files.deleteIfExists(tmp)
    }
}

internal fun readSecret(path: Path, limit: Int = 1_048_576): ByteArray? {
    if (Files.notExists(path, NOFOLLOW_LINKS)) return null
    require(Files.isRegularFile(path, NOFOLLOW_LINKS) && Files.size(path) in 1L..limit.toLong())
    return Files.newInputStream(path, NOFOLLOW_LINKS).use { it.readNBytes(limit + 1).also { result -> require(result.size <= limit) } }
}

private class WindowsVault(private val path: Path) : Vault {
    override fun get() = readSecret(path)?.let { Crypt32Util.cryptUnprotectData(it).decodeToString() }
    override fun save(value: String) = atomicSecret(path, Crypt32Util.cryptProtectData(value.encodeToByteArray()))
}

private class SecretService(private val id: String) : Vault {
    private fun call(command: List<String>, data: String? = null): String? {
        val process = ProcessBuilder(listOf("/usr/bin/secret-tool") + command + listOf("application", "com.euthopiar.Desktop", "store", id))
            .redirectError(ProcessBuilder.Redirect.DISCARD).start()
        try {
            val io = FutureTask {
                process.outputStream.use { if (data != null) it.write(data.encodeToByteArray()) }
                process.inputStream.bufferedReader().use { it.readText().trimEnd() }
            }
            Thread.startVirtualThread(io)
            check(process.waitFor(12, TimeUnit.SECONDS)) { "Secret Service timed out" }
            val result = io.get(1, TimeUnit.SECONDS)
            if (data == null && process.exitValue() == 1) return null
            check(process.exitValue() == 0) { "Secret Service unavailable" }
            return result
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    override fun get() = checkNotNull(call(listOf("lookup"))) { "Keyring item missing or locked" }
    override fun save(value: String) {
        call(listOf("store", "--label=Euthopiar Desktop"), value)
        check(get() == value) { "Could not verify stored credentials" }
    }
}

class EncryptedVault(private val path: Path, private val password: CharArray) : Vault, AutoCloseable {
    init { require(password.size >= 12) }

    private fun transform(mode: Int, salt: ByteArray, iv: ByteArray, data: ByteArray): ByteArray {
        val key = ByteArray(32)
        val kdf = Argon2BytesGenerator()
        kdf.init(Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withSalt(salt).withMemoryAsKB(65536).withIterations(3).withParallelism(1).build())
        try {
            kdf.generateBytes(password, key)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            cipher.updateAAD("com.euthopiar.Desktop/v1".encodeToByteArray())
            return cipher.doFinal(data)
        } finally {
            key.fill(0)
        }
    }

    override fun get(): String? {
        val bytes = readSecret(path) ?: return null
        require(bytes.size >= 45 && bytes.first() == 1.toByte())
        return transform(Cipher.DECRYPT_MODE, bytes.copyOfRange(1, 17), bytes.copyOfRange(17, 29),
            bytes.copyOfRange(29, bytes.size)).decodeToString(throwOnInvalidSequence = true)
    }

    override fun save(value: String) {
        val salt = nonce(16)
        val iv = nonce(12)
        val encrypted = transform(Cipher.ENCRYPT_MODE, salt, iv, value.encodeToByteArray())
        atomicSecret(path, byteArrayOf(1) + salt + iv + encrypted)
    }

    override fun close() = password.fill('\u0000')
}

fun systemVault(os: Platform, config: Path): Vault? {
    if (os == Platform.Windows) return WindowsVault(config.resolve("preferences.dpapi"))
    if (Files.exists(config.resolve("preferences.enc")) || !Files.isExecutable(Path.of("/usr/bin/secret-tool"))) return null
    val marker = config.resolve("keyring.id")
    fun service(id: ByteArray) = SecretService(Base64.getUrlEncoder().encodeToString(id))
    // A temporary D-Bus failure must never mask or overwrite an existing vault.
    readSecret(marker)?.let { return service(it) }
    if (System.getenv("DBUS_SESSION_BUS_ADDRESS").isNullOrBlank()) return null
    val id = nonce(24)
    val store = service(id)
    try {
        store.save("{}")
    } catch (failure: Exception) {
        System.err.println("event=keyring_unavailable cause=${failure.javaClass.simpleName}")
        return null
    }
    atomicSecret(marker, id)
    return store
}
