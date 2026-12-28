package com.stailegrow.lifevpn.core

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.nio.channels.FileChannel
import java.util.Locale

/** Display metadata only: no network or routing/connection changes. */
internal object CountryResolver {
    enum class Source { LABEL, INGRESS }
    data class Country(val code:String,val source:Source)
    private data class Answer(val addresses:List<ByteArray>,val expires:Long)
    private val cache=LinkedHashMap<String,Answer>(16,.75f,true)
    private val literals=LinkedHashMap<String,String?>(16,.75f,true)
    private val generations=MutableStateFlow<Map<String,Long>>(emptyMap())
    fun changesFor(host:String)=generations.map { it[hostKey(host)] ?: 0L }.distinctUntilChanged()
    private var sequence=0L
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val lock=Any()
    private val indexLock=Any()
    @Volatile private var attempted=false
    @Volatile private var index:CountryIndex?=null
    // Android's normal address cache is short-lived; this display-only reuse is capped at 1s.
    // Never use cached addresses for a connection, never initiate a DNS lookup for a badge.
    private const val TTL_NANOS=1_000_000_000L
    private fun hostKey(host:String)=host.trim().trimEnd('.').lowercase(Locale.ROOT)
    fun recordNormalResolution(host:String,addresses:List<InetAddress>) {
        if(IpLiteral.parse(host)!=null)return
        val key=hostKey(host); if(key.isEmpty()||key.length>253)return
        val entry=Answer(if(addresses.size in 1..64)addresses.map{it.address.copyOf()}else emptyList(),System.nanoTime()+TTL_NANOS)
        synchronized(lock){cache[key]=entry;while(cache.size>256)cache.remove(cache.keys.first());generations.value=generations.value.filterKeys{it in cache} + (key to ++sequence)}
        scope.launch {
            delay(1000)
            synchronized(lock){if(cache[key]===entry){cache.remove(key);generations.value=generations.value-key}}
        }
    }
    private fun getIndex(context:Context):CountryIndex? {
        if(!attempted) synchronized(indexLock){if(!attempted){
            index=runCatching {
                context.assets.openFd("country-v1.bin").use{fd->
                    val start=fd.startOffset;val len=fd.length
                    require(len==15_376_616L)
                    fd.createInputStream().use{stream->CountryIndex.read(stream.channel.map(FileChannel.MapMode.READ_ONLY,start,len),CountryIndex.SHA256)}
                }
            }.getOrNull()
            attempted=true
        }}
        return index
    }
    suspend fun resolved(context:Context,label:String,address:String):Country?=withContext(Dispatchers.IO){
        when(val named=CountryLabels.classify(label)){
            is CountryLabels.Decision.Known->return@withContext Country(named.code,Source.LABEL)
            CountryLabels.Decision.Ambiguous->return@withContext null
            CountryLabels.Decision.Absent->Unit
        }
        val literal=IpLiteral.parse(address)
        if(literal!=null){
            if(!IpLiteral.isPublic(literal))return@withContext null
            val key=literal.joinToString(":"){(it.toInt()and 255).toString(16)}
            synchronized(lock){if(literals.containsKey(key))return@withContext literals[key]?.let{Country(it,Source.INGRESS)}}
            val code=getIndex(context)?.lookup(literal)
            synchronized(lock){literals[key]=code;while(literals.size>1024)literals.remove(literals.keys.first())}
            return@withContext code?.let{Country(it,Source.INGRESS)}
        }
        val answer=synchronized(lock){cache[hostKey(address)]?.takeIf{it.expires>System.nanoTime()}}?:return@withContext null
        if(answer.addresses.isEmpty()||answer.addresses.any{!IpLiteral.isPublic(it)})return@withContext null
        val code=getIndex(context)?.consensus(answer.addresses)
        code?.takeIf { answer.expires>System.nanoTime() }?.let{Country(it,Source.INGRESS)}
    }
}
