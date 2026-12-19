package com.euthopiar.data.update

/** Downstream build numbers never reset when the base project changes versions. */
internal object EditionRelease {
    const val LIMIT = 256L * 1024 * 1024
    private val version = Regex("""^v?(\d{1,4}\.\d{1,4}\.\d{1,4})-sakuga\.([1-9]\d{0,8})(-beta|-nightly)?$""")
    fun code(value: String): Int? = version.matchEntire(value)?.groupValues?.get(2)?.toIntOrNull()

    fun eligible(tag: String, pre: Boolean, allowBeta: Boolean, allowNightly: Boolean): Boolean {
        val match = version.matchEntire(tag) ?: return false
        if (!tag.startsWith("v")) return false
        return when (match.groupValues[3]) {
            "" -> !pre
            "-beta" -> pre && allowBeta
            "-nightly" -> pre && allowBeta && allowNightly
            else -> false
        }
    }

    fun asset(tag: String) = "Euthopiar-Sakuga-" + tag.removePrefix("v") + ".apk"
    fun matches(tag: String, size: Long, digest: String, url: String?, repo: String): Boolean =
        tag.startsWith("v") && code(tag) != null && size in 1..LIMIT &&
            Regex("sha256:[0-9a-f]{64}").matches(digest) &&
            url == "$repo/releases/download/$tag/" + asset(tag)

    fun checkBytes(file: java.io.File, size: Long, sha256: String) {
        require(file.length() == size && size in 1..LIMIT) { "Incomplete update" }
        val hash = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                hash.update(buffer, 0, n)
            }
        }
        val actual = hash.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        require("sha256:$actual" == sha256) { "The update failed its integrity check" }
    }
}

fun isRemoteVersionNewer(currentVersion: String, remoteTag: String): Boolean {
    val installed = EditionRelease.code(currentVersion) ?: return false
    return (EditionRelease.code(remoteTag) ?: return false) > installed
}
