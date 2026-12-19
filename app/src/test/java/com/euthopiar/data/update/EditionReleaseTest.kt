package com.euthopiar.data.update

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class EditionReleaseTest {
    val stable = "v1.9.2-sakuga.10002"
    @Test fun channelsAndDowngrades() {
        assertTrue(EditionRelease.eligible(stable,false,false,false))
        assertFalse(EditionRelease.eligible(stable+"-beta",true,false,false))
        assertTrue(EditionRelease.eligible(stable+"-beta",true,true,false))
        assertFalse(EditionRelease.eligible(stable+"-nightly",true,true,false))
        assertTrue(EditionRelease.eligible(stable+"-nightly",true,true,true))
        assertFalse(EditionRelease.eligible(stable+"-beta",false,true,true))
        for (bad in listOf("v1.9.3", "1.9.2", "v1.9.9-sakuga.0", stable+"../evil", stable+"-rc1", stable+"99999999")) {
            assertFalse(EditionRelease.eligible(bad,false,true,true))
        }
        assertTrue(isRemoteVersionNewer("1.9.2-sakuga.10001-beta",stable))
        assertFalse(isRemoteVersionNewer(stable,"v2.0.0-sakuga.9999"))
        assertFalse(isRemoteVersionNewer(stable,stable))
        assertFalse(isRemoteVersionNewer(stable,"v999.0.0"))
    }

    @Test fun trustedAssetsOnly() {
        val repo = "https://github.com/harshsinghalh/Euthopiar"
        val url = "$repo/releases/download/$stable/" + EditionRelease.asset(stable)
        val hash = "sha256:" + "a".repeat(64)
        assertTrue(EditionRelease.matches(stable,80000,hash,url,repo))
        for (bad in listOf(url+".zip",url.replace("https:", "http:"),url.replace("github.com","github.com.bad.test"),
            url.replace("harshsinghalh","TheARCreactorGUY"),url+"?name=1",null))
            assertFalse(EditionRelease.matches(stable,80000,hash,bad,repo))
        assertFalse(EditionRelease.matches(stable,0,hash,url,repo))
        assertFalse(EditionRelease.matches(stable,Long.MAX_VALUE,hash,url,repo))
        assertFalse(EditionRelease.matches(stable,111,"",url,repo))
    }

    @Test fun detectCorruption() {
        val tmp = File.createTempFile("update", ".apk")
        try {
            val digest = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
            tmp.writeText("abc")
            EditionRelease.checkBytes(tmp,3,digest)
            tmp.writeText("abd")
            assertThrows(IllegalArgumentException::class.java) { EditionRelease.checkBytes(tmp,3,digest) }
            tmp.writeText("ab")
            assertThrows(IllegalArgumentException::class.java) { EditionRelease.checkBytes(tmp,3,digest) }
        } finally { tmp.delete() }
    }
}
