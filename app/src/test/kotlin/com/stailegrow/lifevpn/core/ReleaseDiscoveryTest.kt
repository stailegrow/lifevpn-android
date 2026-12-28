package com.stailegrow.lifevpn.core
import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject
import org.json.JSONArray
class ReleaseDiscoveryTest {
    private val current = "3.3.2"
    private val newer = "3.3.3"
    private val canonical = "stailegrow/Life"
    private val prefix = "android-v"
    private val filePrefix = "LifeVPN-"
    private fun release(repo: String, prefix: String, version: String = newer, filePrefix: String = this.filePrefix): JSONObject {
        val tag = prefix + version; val name = "$filePrefix$version.apk"
        return JSONObject().put("tag_name", tag).put("draft", false).put("prerelease", false).put("assets", JSONArray().put(JSONObject().put("name",name).put("size",123L).put("digest","sha256:"+"a".repeat(64)).put("browser_download_url","https://github.com/$repo/releases/download/$tag/$name")))
    }
    @Test fun exactArtifactAndVersionOnly() {
        val r=release(canonical,prefix)
        assertEquals(newer, UpdateChecker.parseRelease(r,canonical,current)?.version)
        assertNull(UpdateChecker.parseRelease(release(canonical,prefix,current),canonical,current))
        assertNull(UpdateChecker.parseRelease(release(canonical,prefix,"999.1.1-other"),canonical,current))
        assertNull(UpdateChecker.parseRelease(release(canonical,"android-tv-v"),canonical,current))
        assertNull(UpdateChecker.parseRelease(release(canonical,prefix,newer,"Wrong-"),canonical,current))
        assertNull(UpdateChecker.parseRelease(release(canonical,prefix).put("draft",true),canonical,current))
        val a=release(canonical,prefix); a.getJSONArray("assets").getJSONObject(0).put("browser_download_url","https://evil.example/evil.apk")
        assertNull(UpdateChecker.parseRelease(a,canonical,current))
        val b=release(canonical,prefix); b.getJSONArray("assets").getJSONObject(0).put("digest","invalid")
        assertNull(UpdateChecker.parseRelease(b,canonical,current))
        assertEquals(newer,UpdateChecker.parseRelease(release("stailegrow/lifevpn-android","v"),"stailegrow/lifevpn-android",current)?.version)
    }
    @Test fun strictURLAndOtherProduct() {
        val url="https://github.com/$canonical/releases/download/$prefix$newer/$filePrefix$newer.apk"
        assertTrue(UpdateChecker.isOwnReleaseAsset(url)); assertFalse(UpdateChecker.isOwnReleaseAsset(url+"?unexpected=1")); assertFalse(UpdateChecker.isOwnReleaseAsset(url.replace("https://", "http://"))); assertFalse(UpdateChecker.isOwnReleaseAsset(url.replace("github.com", "github.com.evil.example")))
    }
    @Test fun selectSourcesAndAvailability() {
        val good = UpdateChecker.parseRelease(release(canonical,prefix),canonical,current)!!
        val seen = java.util.Collections.synchronizedList(mutableListOf<String>())
        val result = UpdateChecker.discover { repo -> seen.add(repo); if (repo == canonical) good else throw IllegalStateException("legacy offline") }
        assertEquals(good, result)
        assertEquals(setOf(canonical,"stailegrow/lifevpn-android"),seen.toSet())
        val legacy = good.copy(repository="stailegrow/lifevpn-android")
        assertEquals(legacy, UpdateChecker.discover { repo -> if(repo == canonical) throw IllegalStateException("offline") else legacy })
        assertEquals(good, UpdateChecker.discover { repo -> if(repo == canonical) good else legacy })
        assertNull(UpdateChecker.discover { null })
    }

    @Test fun staggeredTVLatestAndLegacyBridge() {
        // The global latest is a later TV artifact, not a phone update.
        val tvLast = release(canonical,"android-tv-v","9.0.0-tv.1","LifeVPN-TV-")
        val phoneNext = release(canonical,prefix,"3.3.4")
        val bridge = release("stailegrow/lifevpn-android","v",newer)
        val legacyApi = mapOf("https://api.github.com/repos/stailegrow/lifevpn-android/releases/latest" to bridge)
        val legacyCandidate = UpdateChecker.parseRelease(legacyApi.getValue("https://api.github.com/repos/stailegrow/lifevpn-android/releases/latest"),"stailegrow/lifevpn-android",current)!!
        assertEquals("https://github.com/stailegrow/lifevpn-android/releases/download/v3.3.3/LifeVPN-3.3.3.apk",legacyCandidate.downloadUrl)
        assertNull(UpdateChecker.parseRelease(tvLast,canonical,legacyCandidate.version))
        val found=UpdateChecker.discover { repo -> if(repo==canonical) listOf(tvLast,phoneNext).mapNotNull{UpdateChecker.parseRelease(it,repo,legacyCandidate.version)}.single() else UpdateChecker.parseRelease(bridge,repo,legacyCandidate.version) }
        assertEquals("3.3.4",found?.version)
        assertEquals("https://github.com/stailegrow/Life/releases/download/android-v3.3.4/LifeVPN-3.3.4.apk",found?.downloadUrl)
    }

    @Test fun canonicalHttp404UsesRealLegacyParsingWithoutNetwork() {
        val legacy="stailegrow/lifevpn-android"
        val response=release(legacy,"v").toString()
        val seen=java.util.Collections.synchronizedList(mutableListOf<String>())
        fun fixture(url:String,code:Int,body:String)=object:java.net.HttpURLConnection(java.net.URL(url)) {
            override fun connect() { error("No real socket") }
            override fun disconnect() {}
            override fun usingProxy()=false
            override fun getResponseCode()=code
            override fun getInputStream()=java.io.ByteArrayInputStream(body.toByteArray())
        }
        val actual=UpdateChecker.discover { repo -> UpdateChecker.loadRepo(repo,current){url->
            seen.add(url);if(repo==canonical)fixture(url,404,"") else fixture(url,200,response)
        } }
        assertEquals(legacy,actual?.repository);assertEquals(newer,actual?.version)
        assertEquals(setOf("https://api.github.com/repos/$canonical/releases?per_page=100","https://api.github.com/repos/$legacy/releases/latest"),seen.toSet())
        val wrong=JSONArray().put(release(canonical,prefix,"9.0.0","wrong-")).put(release(canonical,"android-tv-v","9.0.0-tv.1","LifeVPN-TV-"))
        val fallback=UpdateChecker.discover { repo->UpdateChecker.loadRepo(repo,current){url->fixture(url,200,if(repo==canonical)wrong.toString() else response)} }
        assertEquals(legacy,fallback?.repository);assertEquals(newer,fallback?.version)
    }

    @Test fun exact340LegacyBridgeAndCanonicalOnlyFutureRelease() {
        val legacy="stailegrow/lifevpn-android"
        val bridgeVersion="3.4.0"
        val oldEntry=release(legacy,"v",bridgeVersion)
        val canonicalEntry=release(canonical,prefix,bridgeVersion)
        val old=UpdateChecker.parseRelease(oldEntry,legacy,"3.3.2")!!
        val new=UpdateChecker.parseRelease(canonicalEntry,canonical,"3.3.2")!!
        assertEquals(bridgeVersion,old.version);assertEquals(bridgeVersion,new.version)
        assertEquals("https://github.com/$legacy/releases/download/v3.4.0/LifeVPN-3.4.0.apk",old.downloadUrl)
        assertEquals("https://github.com/$canonical/releases/download/android-v3.4.0/LifeVPN-3.4.0.apk",new.downloadUrl)
        assertTrue(UpdateChecker.isOwnReleaseAsset(old.downloadUrl));assertTrue(UpdateChecker.isOwnReleaseAsset(new.downloadUrl))
        assertEquals(old.sha256,new.sha256);assertEquals(new,UpdateChecker.discover{if(it==canonical)new else old})
        assertEquals(old,UpdateChecker.discover{if(it==canonical)null else old})
        assertNotNull(UpdateChecker.parseRelease(oldEntry,legacy,"3.3.3"))
        assertNull(UpdateChecker.parseRelease(oldEntry,legacy,bridgeVersion))
        assertNull(UpdateChecker.parseRelease(canonicalEntry,canonical,bridgeVersion))
        val tvSame=release(canonical,"android-tv-v",bridgeVersion,"LifeVPN-TV-")
        assertNull(UpdateChecker.parseRelease(tvSame,canonical,"3.3.2"))
        val next=release(canonical,prefix,"3.4.1")
        val future=UpdateChecker.discover { repo ->
            if(repo==canonical) listOf(tvSame,canonicalEntry,next).mapNotNull{UpdateChecker.parseRelease(it,repo,bridgeVersion)}.single()
            else UpdateChecker.parseRelease(oldEntry,repo,bridgeVersion)
        }
        assertEquals("3.4.1",future?.version)
        assertEquals("https://github.com/$canonical/releases/download/android-v3.4.1/LifeVPN-3.4.1.apk",future?.downloadUrl)
    }

}
