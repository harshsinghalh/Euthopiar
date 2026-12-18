package com.euthopiar.desktop

import androidx.compose.runtime.*
import com.euthopiar.data.profile.ProfileType
import com.euthopiar.data.profile.ProfileType.*
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

const val PRIMARY_ID = "default_user"
private const val DIRECTORY_KEY = "desktopProfiles"
private val validId = Regex("default_user|cinema_user|[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}")
private val validAvatar = Regex("default[1-8]")

private fun pinDigest(pin: String): ByteArray {
    require(pin.length == 4 && pin.all { it in '0'..'9' })
    // Match Android's SHA-256 encoding. This verifier only lives inside the encrypted vault.
    return MessageDigest.getInstance("SHA-256").digest(pin.encodeToByteArray())
}

@Serializable
data class DesktopProfile(
    val id: String,
    val name: String,
    val type: ProfileType,
    val avatarId: String,
    val pinHash: String? = null,
    val failures: Int = 0,
    val retryAt: Long = 0
) {
    init {
        require(validId.matches(id) && validAvatar.matches(avatarId))
        require(name.isNotBlank() && name.length <= 20 && name.none(Char::isISOControl))
        require((type == ADMIN) == (id == PRIMARY_ID))
        require(pinHash == null || pinHash.matches(Regex("[0-9a-f]{64}")))
        require(failures in 0..4 && retryAt >= 0)
    }
    val kids get() = type == KIDS
    val guest get() = type == GUEST
    val administrator get() = type == ADMIN
    fun matches(pin: String): Boolean {
        val expected = pinHash ?: return true
        if (pin.length != 4 || !pin.all { it in '0'..'9' }) return false
        return MessageDigest.isEqual(HexFormat.of().parseHex(expected), pinDigest(pin))
    }

    fun paths(root: AppPaths): AppPaths {
        if (administrator) return root
        fun privateFolder(parent: Path): Path {
            val group = parent.resolve("profiles")
            Files.createDirectories(group)
            require(Files.isDirectory(group, NOFOLLOW_LINKS) && group.toRealPath().parent == parent.toRealPath())
            val dir = group.resolve(id)
            Files.createDirectories(dir)
            require(Files.isDirectory(dir, NOFOLLOW_LINKS) && dir.toRealPath().parent == group.toRealPath())
            return dir
        }
        return AppPaths(privateFolder(root.config), privateFolder(root.data), privateFolder(root.cache)).prepare()
    }
}

@Serializable
private data class Directory(
    @kotlinx.serialization.Required
    val rows: List<DesktopProfile> = listOf(
        DesktopProfile(PRIMARY_ID, "Primary", ADMIN, "default1"),
        DesktopProfile("cinema_user", "Cinema", STANDARD, "default2")
    ),
    val stores: Map<String, Settings> = emptyMap(),
    val deleted: Set<String> = emptySet()
) {
    init {
        val ids = rows.map { it.id }.toSet()
        require(ids.size == rows.size && PRIMARY_ID in ids && deleted.none { it in ids })
        require(stores.keys.all { it != PRIMARY_ID && it in ids })
        require(rows.none { it.kids } || rows.single { it.administrator }.pinHash != null)
    }
}

data class ProfileDraft(
    val name: String, val type: ProfileType, val avatarId: String,
    val newPin: String? = null, val clearPin: Boolean = false
)

/** All profile and queue mutations share one vault writer. A late callback always
 * writes to its original profile, even when another profile is on screen. */
class Profiles(private val clock: () -> Long = System::currentTimeMillis) : AutoCloseable {
    private val mutex = Mutex()
    private val codec = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var vault: Vault? = null
    private var directory by mutableStateOf(Directory())
    private var primary = Settings()
    val rows get() = directory.rows
    val hasKids get() = rows.any { it.kids }
    val removed get() = directory.deleted
    fun profile(id: String) = rows.single { it.id == id }

    suspend fun open(store: Vault) = mutex.withLock {
        check(vault == null)
        val root = withContext(Dispatchers.IO) { codec.parseToJsonElement(store.get() ?: "{}").jsonObject }
        val records = root[DIRECTORY_KEY]?.let { codec.decodeFromJsonElement<Directory>(it) } ?: Directory()
        val original = codec.decodeFromJsonElement<Settings>(root)
        primary = original
        directory = records
        vault = store
    }

    private suspend fun commit(next: Directory, settings: Settings = primary) {
        val target = checkNotNull(vault)
        val data = buildJsonObject {
            codec.encodeToJsonElement(settings).jsonObject.forEach { (key, value) -> put(key, value) }
            put(DIRECTORY_KEY, codec.encodeToJsonElement(next))
        }
        withContext(NonCancellable) {
            withContext(Dispatchers.IO) { target.save(data.toString()) }
            primary = settings
            directory = next
        }
    }

    private fun replace(updated: DesktopProfile) = directory.copy(
        rows = rows.map { if (it.id == updated.id) updated else it }
    )

    // With a Kids profile present, even an otherwise unlocked adult or guest
    // requires the owner's PIN. There is no unguarded exit via a sibling.
    fun gate(id: String): DesktopProfile? {
        val target = profile(id)
        return when {
            target.pinHash != null -> target
            hasKids && !target.kids -> profile(PRIMARY_ID)
            else -> null
        }
    }

    fun secondsRemaining(id: String) = ((gate(id)?.retryAt ?: 0L) - clock()).coerceAtLeast(0).let { (it + 999) / 1000 }

    suspend fun authenticate(id: String, pin: String): Boolean = mutex.withLock {
        val locked = gate(id) ?: return@withLock true
        if (secondsRemaining(id) > 0) return@withLock false
        val correct = locked.matches(pin)
        if (correct && locked.failures == 0 && locked.retryAt == 0L) return@withLock true
        val failures = if (correct) 0 else locked.failures + 1
        commit(replace(locked.copy(failures = failures % 5, retryAt = if (failures >= 5) clock() + 30_000 else 0)))
        correct
    }

    suspend fun save(actor: String, existing: String?, draft: ProfileDraft) = mutex.withLock {
        require(profile(actor).administrator)
        val current = existing?.let(::profile)
        require(current == null || current.type == draft.type)
        require(!(draft.clearPin && draft.newPin != null))
        val hash = when {
            draft.clearPin -> null
            draft.newPin != null -> HexFormat.of().formatHex(pinDigest(draft.newPin))
            else -> current?.pinHash
        }
        val reset = current?.pinHash != hash
        val next = DesktopProfile(existing ?: UUID.randomUUID().toString(), draft.name.trim(), draft.type,
            draft.avatarId, hash, if (reset) 0 else current?.failures ?: 0, if (reset) 0 else current?.retryAt ?: 0)
        if (current != null) commit(replace(next)) else commit(directory.copy(rows = rows + next))
        next.id
    }

    suspend fun delete(actor: String, id: String) = mutex.withLock {
        require(profile(actor).administrator && !profile(id).administrator)
        // Keep offline files on disk. Never reuse a deleted ID or expose its settings to another user.
        commit(directory.copy(rows = rows.filterNot { it.id == id }, stores = directory.stores - id,
            deleted = directory.deleted + id))
    }

    fun settings(id: String): Settings {
        val p = profile(id)
        if (p.administrator) return primary
        val initial = Settings(addons = primary.addons, scale = primary.scale)
        if (p.guest) return initial
        val saved = directory.stores[id] ?: initial
        return if (p.kids) saved.copy(addons = primary.addons, trakt = null, simkl = null, redirect = null,
            debrid = emptyMap(), customPlayer = null) else saved
    }

    suspend fun persist(id: String, settings: Settings) = mutex.withLock {
        val p = profile(id)
        require(!p.guest)
        if (p.administrator) commit(directory, settings)
        else commit(directory.copy(stores = directory.stores + (id to settings)))
    }

    override fun close() {
        (vault as? EncryptedVault)?.close()
        vault = null
    }
}
