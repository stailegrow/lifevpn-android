package com.stailegrow.lifevpn.core

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class CountryIndexTest {
    private val fixture=javaClass.getResourceAsStream("/synthetic-country-fixture.bin")!!.use{it.readBytes()}
    private val index=CountryIndex.read(ByteBuffer.wrap(fixture))
    @Test fun lookupBoundariesAndConservativePrivatePolicy(){
        val tests=mapOf("8.8.8.0" to "US","8.8.8.255" to "US","8.8.9.0" to null,"9.9.9.1" to "CH","10.0.0.1" to null,"192.0.2.1" to null,"::ffff:8.8.8.8" to "US","[::ffff:8.8.8.8]" to "US","2001:db8::1" to null,"2606:4700::1" to "US","2606:4700::ffff" to "US","2606:4700::1:0" to null,"2a00:1450::1" to "GB","fc00::1" to null,"::1" to null,"unresolved.example" to null,"100.64.0.1" to null,"224.0.0.1" to null,"2002::1" to null,"3fff::1" to null)
        tests.forEach{(ip,want)->assertEquals(ip,want,index.lookup(ip))}
        listOf("foo.example",":::1","1::2::3","01.2.3.4","256.1.1.1","1.2.3","fe80::1%wlan0","2001::a::b").forEach{assertNull(it,IpLiteral.parse(it))}
    }
    @Test fun consensusRequiresEveryAnswerSameAndPublic(){
        fun values(vararg s:String)=s.map{IpLiteral.parse(it)!!}
        assertEquals("US",index.consensus(values("8.8.8.8","2606:4700::1")))
        assertNull(index.consensus(values("8.8.8.8","9.9.9.9")))
        assertNull(index.consensus(values("8.8.8.8","10.0.0.1")))
        assertNull(index.consensus(values("8.8.8.8","8.8.9.0")))
        assertNull(index.consensus(emptyList()))
    }
    @Test fun explicitLabelsAreExactAndPreservePriority(){
        val m=mapOf("Singapore #2" to "SG","Сингапур #2" to "SG","🇸🇬 Singapore" to "SG","SG - Singapore 2" to "SG","Netherlands" to "NL","Paraguay" to "PY","Парагвай" to "PY","🇵🇾 PY" to "PY","🇸🇬 Singapore · Netherlands" to "SG")
        m.forEach{(label,code)->assertEquals(label,CountryLabels.Decision.Known(code),CountryLabels.classify(label))}
        listOf("USSR","Fast node","Frankfurt","NLhostname","example.invalid").forEach{assertEquals(it,CountryLabels.Decision.Absent,CountryLabels.classify(it))}
        listOf("NL / SG","🇳🇱 🇸🇬","Singapore / Netherlands","🇽🇰 Kosovo").forEach{assertEquals(it,CountryLabels.Decision.Ambiguous,CountryLabels.classify(it))}
        assertEquals("SG",(CountryLabels.classify("Singapore") as CountryLabels.Decision.Known).code) // no ingress inference
        assertEquals(249,CountryLabels.iso.size);assertFalse("XK" in CountryLabels.iso);assertFalse("ZZ" in CountryLabels.iso)
    }
    @Test fun malformedIndexFailsClosed(){
        fun rejects(data:ByteArray){try {CountryIndex.read(ByteBuffer.wrap(data));fail("Accepted corrupt index")}catch(_:IllegalArgumentException){}}
        rejects(fixture.copyOf(fixture.size-1)); rejects(fixture.copyOf(5)); rejects(fixture.copyOf().apply{this[0]=0})
        rejects(fixture.copyOf().apply{this[56]='Z'.code.toByte();this[57]='Z'.code.toByte()})
        rejects(fixture.copyOf().apply{this[7]=2})
        rejects(fixture.copyOf().apply { for(i in 0..3)this[58+i]=this[48+i] }) // overlap next row
        try {CountryIndex.read(ByteBuffer.wrap(fixture),"0".repeat(64));fail("Bad digest accepted")}catch(_:IllegalArgumentException){}
    }
    @Test fun packagedDatabaseAndEveryFlagMatchPinnedInputs(){
        val dir=listOf(File("src/main/assets"),File("app/src/main/assets")).first{File(it,"country-v1.bin").exists()}
        val data=File(dir,"country-v1.bin")
        val real=data.inputStream().use{CountryIndex.read(it.channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY,0,data.length()),CountryIndex.SHA256)}
        assertNotNull(real.lookup("8.8.8.8"));assertNull(real.lookup("192.0.2.1"))
        assertEquals(CountryLabels.iso,File(dir,"country-flags").listFiles()!!.filter{it.extension=="png"}.map{it.nameWithoutExtension.uppercase()}.toSet())
    }
}
