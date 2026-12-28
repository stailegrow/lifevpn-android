package com.stailegrow.lifevpn.core

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class HomeHeroPreferenceTest {
    private fun prefs(values: MutableMap<String,Any>): SharedPreferences {
        lateinit var editor: SharedPreferences.Editor
        editor = Proxy.newProxyInstance(javaClass.classLoader,arrayOf(SharedPreferences.Editor::class.java)) { _,method,args ->
            when(method.name) {
                "putBoolean" -> { values[args[0] as String] = args[1]; editor }
                "apply" -> null
                else -> error(method.name)
            }
        } as SharedPreferences.Editor
        return Proxy.newProxyInstance(javaClass.classLoader,arrayOf(SharedPreferences::class.java)) { _,method,args ->
            when(method.name) {
                "getBoolean" -> values[args[0] as String] ?: args[1]
                "edit" -> editor
                else -> error(method.name)
            }
        } as SharedPreferences
    }
    @Test fun oldPrefsDefaultTopAndBothSelectionsSurviveReload() {
        val disk = mutableMapOf<String,Any>("bypass_lan" to true,"live_background" to false)
        assertFalse(HomeHeroPreference.read(prefs(disk)))
        HomeHeroPreference.write(prefs(disk),true)
        assertTrue(HomeHeroPreference.read(prefs(disk)))
        HomeHeroPreference.write(prefs(disk),false)
        assertFalse(HomeHeroPreference.read(prefs(disk)))
        assertEquals(true,disk["bypass_lan"]);assertEquals(false,disk["live_background"])
    }
}
