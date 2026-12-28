package com.stailegrow.lifevpn.pairing

import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Shared Android phone/TV wire contract. Never print an offer or its QR text. */
class PairingOffer internal constructor(val host:String,val port:Int,val sid:String,internal val key:ByteArray,val expiresAt:Long) {
    override fun toString()="PairingOffer(redacted)"
    fun qrText():String=PairingProtocol.qr(this)
}
data class PairingSubscription(val name:String,val url:String) { override fun toString()="PairingSubscription(redacted)" }
object PairingProtocol {
    const val TTL_MS=120_000L
    const val MAX_PLAINTEXT=65_536
    const val MAX_FRAME=65_564
    private val random=SecureRandom()
    private const val ALPHABET="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    fun isPrivateIPv4(host:String):Boolean {
        val parts=host.split('.');if(parts.size!=4)return false
        val n=parts.map{if(it.isEmpty()||it.length>3||it.any{c->c !in '0'..'9'}||(it.length>1&&it[0]=='0'))return false else it.toIntOrNull()?:return false}
        return n.all{it in 0..255}&&(n[0]==10||(n[0]==172&&n[1] in 16..31)||(n[0]==192&&n[1]==168))
    }
    fun create(host:String,port:Int,now:Long=System.currentTimeMillis()):PairingOffer {
        require(isPrivateIPv4(host)&&port in 1024..65535)
        return PairingOffer(host,port,b64(ByteArray(16).also(random::nextBytes)),ByteArray(32).also(random::nextBytes),now+TTL_MS)
    }
    fun qr(offer:PairingOffer):String="lifevpn-tv://pair?v=1&host=${offer.host}&port=${offer.port}&sid=${offer.sid}&key=${b64(offer.key)}&exp=${offer.expiresAt}"
    fun parse(raw:String,now:Long=System.currentTimeMillis()):PairingOffer {
        require(raw.length<=512)
        val u=URI(raw);require(u.scheme=="lifevpn-tv"&&u.host=="pair"&&u.rawPath.isNullOrEmpty()&&u.rawFragment==null&&u.rawUserInfo==null&&u.port==-1)
        val pairs=u.rawQuery?.split('&')?:throw IllegalArgumentException("Invalid pairing QR")
        val values=pairs.associate{val a=it.split('=',limit=2);require(a.size==2);a[0] to a[1]}
        require(pairs.size==6&&values.keys==setOf("v","host","port","sid","key","exp")&&values["v"]=="1")
        val host=values.getValue("host");val port=values.getValue("port").toInt();require(isPrivateIPv4(host)&&port in 1024..65535)
        val sid=values.getValue("sid");require(decode64(sid).size==16)
        val key=decode64(values.getValue("key"));require(key.size==32)
        val exp=values.getValue("exp").toLong();require(exp>=now-5_000&&exp<=now+TTL_MS+30_000)
        return PairingOffer(host,port,sid,key,exp)
    }
    fun validSubscription(value:PairingSubscription):Boolean=runCatching {
        require(value.name.length<=128&&value.name.none{it.isISOControl()}&&value.url.length in 9..4096&&value.url.none{it.isISOControl()})
        val uri=URI(value.url);require(uri.scheme?.lowercase() in listOf("http","https")&&!uri.host.isNullOrBlank()&&uri.rawUserInfo==null&&uri.port in -1..65535)
        true
    }.getOrDefault(false)
    fun encodeRequest(offer:PairingOffer,subscriptions:List<PairingSubscription>):ByteArray {
        require(subscriptions.size in 1..8&&subscriptions.all(::validSubscription))
        val payload=JSONObject().put("subscriptions",JSONArray().apply{subscriptions.forEach{put(JSONObject().put("name",it.name).put("url",it.url))}}).toString().toByteArray(Charsets.UTF_8)
        return seal(offer,"request",payload)
    }
    fun decodeRequest(offer:PairingOffer,frame:ByteArray):List<PairingSubscription> {
        val j=JSONObject(open(offer,"request",frame).toString(Charsets.UTF_8));require(j.keys().asSequence().toSet()==setOf("subscriptions"))
        val list=j.getJSONArray("subscriptions");require(list.length() in 1..8)
        return List(list.length()){i->val item=list.getJSONObject(i);require(item.keys().asSequence().toSet()==setOf("name","url"));PairingSubscription(item.getString("name"),item.getString("url")).also{require(validSubscription(it))}}
    }
    fun encodeAck(offer:PairingOffer)=seal(offer,"ack","{\"status\":\"received\"}".toByteArray(Charsets.UTF_8))
    fun decodeAck(offer:PairingOffer,frame:ByteArray):Boolean=runCatching{val j=JSONObject(open(offer,"ack",frame).toString(Charsets.UTF_8));j.keys().asSequence().toSet()==setOf("status")&&j.getString("status")=="received"}.getOrDefault(false)
    fun writeFrame(output:OutputStream,frame:ByteArray){require(frame.size in 28..MAX_FRAME);DataOutputStream(output).apply{writeInt(frame.size);write(frame);flush()}}
    fun readFrame(input:InputStream):ByteArray {val d=DataInputStream(input);val length=d.readInt();require(length in 28..MAX_FRAME);return ByteArray(length).also{d.readFully(it)}}
    private fun aad(offer:PairingOffer,direction:String)="LifeVPN-TV/v1/$direction/${offer.sid}".toByteArray(Charsets.UTF_8)
    private fun seal(offer:PairingOffer,direction:String,payload:ByteArray):ByteArray {
        require(payload.size in 1..MAX_PLAINTEXT)
        val iv=ByteArray(12).also(random::nextBytes);val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE,SecretKeySpec(offer.key,"AES"),GCMParameterSpec(128,iv));c.updateAAD(aad(offer,direction))
        return iv+c.doFinal(payload)
    }
    private fun open(offer:PairingOffer,direction:String,frame:ByteArray):ByteArray {
        require(frame.size in 28..MAX_FRAME);val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,SecretKeySpec(offer.key,"AES"),GCMParameterSpec(128,frame.copyOfRange(0,12)));c.updateAAD(aad(offer,direction))
        return c.doFinal(frame,12,frame.size-12).also{require(it.size<=MAX_PLAINTEXT)}
    }
    private fun b64(bytes:ByteArray):String {val out=StringBuilder();var acc=0;var bits=0;for(byte in bytes){acc=(acc shl 8) or (byte.toInt()and 255);bits+=8;while(bits>=6){bits-=6;out.append(ALPHABET[(acc shr bits)and 63])}};if(bits>0)out.append(ALPHABET[(acc shl (6-bits))and 63]);return out.toString()}
    private fun decode64(text:String):ByteArray {val out=java.io.ByteArrayOutputStream();var acc=0;var bits=0;for(ch in text){val i=ALPHABET.indexOf(ch);require(i>=0);acc=(acc shl 6)or i;bits+=6;if(bits>=8){bits-=8;out.write((acc shr bits)and 255)}};val bytes=out.toByteArray();require(b64(bytes)==text);return bytes}
}
