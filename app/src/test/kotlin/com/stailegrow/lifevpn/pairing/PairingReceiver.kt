package com.stailegrow.lifevpn.pairing

import java.io.Closeable
import java.io.FilterInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Explicit LAN scope: same actual private IPv4 subnet, not host/network/broadcast. */
data class PairingLan(val host:String,val prefix:Int) {
    init { require(PairingProtocol.isPrivateIPv4(host)&&prefix in 8..30) }
    fun allows(peer:String):Boolean {
        if(!PairingProtocol.isPrivateIPv4(peer)||peer==host)return false
        fun bits(ip:String)=ip.split('.').fold(0L){n,a->(n shl 8) or a.toLong()}
        val mask=(0xffffffffL shl (32-prefix))and 0xffffffffL
        val network=bits(host)and mask;val b=bits(peer)
        return b and mask==network&&b!=network&&b!=(network or (mask xor 0xffffffffL))
    }
}
sealed class PairingReceiveResult {
    data class Received(val subscriptions:List<PairingSubscription>):PairingReceiveResult()
    data object Expired:PairingReceiveResult()
    data object Cancelled:PairingReceiveResult()
    data object Failed:PairingReceiveResult()
}
/** Local ephemeral listener. No network service survives the TV pairing screen,
 * no logging or detailed error, no plaintext request/ACK. */
class PairingReceiver private constructor(private val listener:ServerSocket,val offer:PairingOffer,private val allows:(String)->Boolean,ttlMs:Long):Closeable {
    private val deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(ttlMs)
    private val closed=AtomicBoolean(false);private val consumed=AtomicBoolean(false);private val awaiting=AtomicBoolean(false);private val active=AtomicReference<Socket?>(null)
    val localPort get()=listener.localPort
    private fun remainingMillis()=TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime()).coerceAtLeast(0)
    fun await():PairingReceiveResult {
        if(!awaiting.compareAndSet(false,true))return PairingReceiveResult.Failed
        var invalid=0
        try {
            while(!closed.get()&&!consumed.get()&&remainingMillis()>0&&invalid<8){
                listener.soTimeout=minOf(remainingMillis().coerceAtLeast(1),250).toInt()
                val socket=try{listener.accept()}catch(_:SocketTimeoutException){continue}
                active.set(socket)
                socket.use { peer->
                    if(closed.get()||!allows(peer.inetAddress.hostAddress.orEmpty())){invalid++;active.compareAndSet(peer,null);return@use}
                    try {
                        val bounded=object:FilterInputStream(peer.getInputStream()){
                            private fun check(){val remain=remainingMillis();if(remain<=0||closed.get())throw IOException("Pairing closed");peer.soTimeout=minOf(remain,3000).coerceAtLeast(1).toInt()}
                            override fun read():Int {check();return super.read()}
                            override fun read(b:ByteArray,off:Int,len:Int):Int {check();return super.read(b,off,len)}
                        }
                        val subs=PairingProtocol.decodeRequest(offer,PairingProtocol.readFrame(bounded))
                        if(remainingMillis()<=0||closed.get()||!consumed.compareAndSet(false,true))return PairingReceiveResult.Expired
                        // Stop accepting BEFORE sending the authenticated receipt. The TV will
                        // only fetch subscriptions after a separate on-screen confirmation.
                        listener.close()
                        if(closed.get())return PairingReceiveResult.Cancelled
                        PairingProtocol.writeFrame(peer.getOutputStream(),PairingProtocol.encodeAck(offer))
                        return PairingReceiveResult.Received(subs)
                    } catch(_:Exception){invalid++}
                    finally{active.compareAndSet(peer,null)}
                }
            }
            return if(closed.get())PairingReceiveResult.Cancelled else if(remainingMillis()<=0)PairingReceiveResult.Expired else PairingReceiveResult.Failed
        } catch(_:Exception){return if(closed.get())PairingReceiveResult.Cancelled else PairingReceiveResult.Failed}
        finally{close();offer.key.fill(0);awaiting.set(false)}
    }
    override fun close(){if(closed.compareAndSet(false,true)){runCatching{listener.close()};runCatching{active.getAndSet(null)?.close()};if(!awaiting.get())offer.key.fill(0)}}
    companion object {
        fun open(lan:PairingLan):PairingReceiver {
            val socket=ServerSocket();try{socket.bind(InetSocketAddress(InetAddress.getByName(lan.host),0),2);return PairingReceiver(socket,PairingProtocol.create(lan.host,socket.localPort),lan::allows,PairingProtocol.TTL_MS)}catch(e:Exception){socket.close();throw e}
        }
        /** Loopback-only test harness uses the identical production state machine. */
        internal fun loopbackForTest(ttlMs:Long=3000):PairingReceiver {
            val socket=ServerSocket();socket.bind(InetSocketAddress("127.0.0.1",0),2)
            return PairingReceiver(socket,PairingProtocol.create("192.168.10.2",socket.localPort),{it=="127.0.0.1"},ttlMs)
        }
    }
}
