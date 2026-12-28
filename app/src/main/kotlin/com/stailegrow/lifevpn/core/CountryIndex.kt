package com.stailegrow.lifevpn.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale

/** Immutable LFCI v1 reader. No networking or DNS in this file. */
internal class CountryIndex private constructor(private val data: ByteBuffer, private val n4: Int, private val n6: Int) {
    companion object {
        const val SHA256 = "0a59266fff0ef3289ff8463662b853a7aac2a7e4c18ea372886095040a5bd4a0"
        private const val HEADER = 48
        private const val MAX_ROWS = 2_000_000L
        fun read(buffer: ByteBuffer, expectedSha256: String? = null): CountryIndex {
            val b = buffer.asReadOnlyBuffer().order(ByteOrder.BIG_ENDIAN)
            require(b.remaining() >= HEADER && b.position() == 0)
            require(b.getInt(0) == 0x4c464349 && b.getInt(4) == 1)
            val n4 = b.getInt(8); val n6 = b.getInt(12)
            require(n4 >= 0 && n6 >= 0 && n4.toLong()+n6 <= MAX_ROWS)
            require(HEADER + 10L*n4 + 34L*n6 == b.limit().toLong())
            if (expectedSha256 != null) {
                val digest = MessageDigest.getInstance("SHA-256").apply { update(b.duplicate()) }.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                require(digest == expectedSha256) { "Country index digest mismatch" }
            }
            val index = CountryIndex(b,n4,n6)
            index.validate(4,n4,HEADER)
            index.validate(16,n6,HEADER+10*n4)
            return index
        }
    }
    private fun u(offset: Int) = data.get(offset).toInt() and 255
    private fun compare(a: Int,b: Int,len:Int):Int {
        repeat(len) { i -> val d=u(a+i)-u(b+i); if(d!=0)return d }; return 0
    }
    private fun compare(a: Int,b: ByteArray):Int {
        b.indices.forEach { i -> val d=u(a+i)-(b[i].toInt() and 255); if(d!=0)return d }; return 0
    }
    private fun validate(len:Int,count:Int,base:Int) {
        val step=2*len+2
        for(i in 0 until count){
            val off=base+i*step
            require(compare(off,off+len,len)<=0)
            if (i>0) require(compare(off-step+len,off,len)<0)
            require(CountryLabels.validLetters(u(off+2*len),u(off+2*len+1)))
        }
    }
    fun lookup(input: ByteArray):String? {
        val address=IpLiteral.normalize(input) ?: return null
        if (!IpLiteral.isPublic(address)) return null
        val len=address.size; val count=if(len==4)n4 else n6; val base=if(len==4)HEADER else HEADER+10*n4; val step=2*len+2
        var lo=0; var hi=count
        while(lo<hi){val mid=(lo+hi)/2;if(compare(base+mid*step,address)<=0)lo=mid+1 else hi=mid}
        if(lo==0)return null
        val off=base+(lo-1)*step
        return if(compare(off+len,address)>=0) "${u(off+2*len).toChar()}${u(off+2*len+1).toChar()}" else null
    }
    fun lookup(literal:String): String?=IpLiteral.parse(literal)?.let(::lookup)
    fun consensus(addresses:List<ByteArray>):String? {
        if(addresses.isEmpty())return null
        val country=lookup(addresses.first())?:return null
        return country.takeIf { addresses.all { lookup(it)==country } }
    }
}

/** Strict literal parser: malformed strings never fall through to a resolver. */
internal object IpLiteral {
    private fun ipv4(s:String): ByteArray? {
        val parts=s.split('.')
        if(parts.size!=4)return null
        val values=parts.map { p -> if(p.isEmpty() || p.length>3 || p.any{it !in '0'..'9'} || (p.length>1 && p[0]=='0'))return null; p.toIntOrNull()?.takeIf{it in 0..255}?:return null }
        return values.map{it.toByte()}.toByteArray()
    }
    fun parse(input:String):ByteArray? {
        var s=input.trim(); if(s.startsWith('[')&&s.endsWith(']'))s=s.substring(1,s.length-1)
        if(s.length>64)return null
        if(':' !in s)return ipv4(s)
        if(s.any { it !in "0123456789abcdefABCDEF:." })return null
        if('.' in s){val i=s.lastIndexOf(':');if(i<0)return null;val v=ipv4(s.substring(i+1))?:return null;s=s.substring(0,i+1)+((v[0].toInt()and 255)*256+(v[1].toInt()and 255)).toString(16)+":"+((v[2].toInt()and 255)*256+(v[3].toInt()and 255)).toString(16)}
        val double=s.indexOf("::");if(double!=-1 && s.indexOf("::",double+2)!=-1)return null
        fun words(part:String):List<Int>? {
            if(part.isEmpty())return emptyList()
            return part.split(':').map{if(it.isEmpty()||it.length>4)return null;it.toIntOrNull(16)?:return null}
        }
        val a=words(if(double<0)s else s.substring(0,double))?:return null
        val b=words(if(double<0)"" else s.substring(double+2))?:return null
        val count=a.size+b.size
        if((double<0&&count!=8)||(double>=0&&count>=8))return null
        val all=a+List(8-count){0}+b
        return normalize(ByteArray(16){i->(if(i%2==0)all[i/2] ushr 8 else all[i/2]).toByte()})
    }
    fun normalize(bytes:ByteArray):ByteArray?= when(bytes.size){4->bytes;16->if((0 until 10).all{bytes[it]==0.toByte()}&&bytes[10]==(-1).toByte()&&bytes[11]==(-1).toByte())bytes.copyOfRange(12,16) else bytes;else->null}
    fun isPublic(bytes:ByteArray):Boolean {
        val a=normalize(bytes)?:return false
        fun b(n:Int)=a[n].toInt() and 255
        if(a.size==4){val x=b(0);val y=b(1);val z=b(2);return !(x==0||x==10||x==127||x>=224||(x==100&&y in 64..127)||(x==169&&y==254)||(x==172&&y in 16..31)||(x==192&&((y==0&&z in listOf(0,2))||(y==88&&z==99)||y==168))||(x==198&&(y==18||y==19||(y==51&&z==100)))||(x==203&&y==0&&z==113))}
        // Conservative globally routed 2000::/3, excluding special-use blocks.
        if((b(0) and 0xe0) != 0x20)return false
        if(b(0)==0x20&&b(1)==1&&((b(2) and 0xfe)==0 || (b(2)==0x0d&&b(3)==0xb8)))return false
        if(b(0)==0x20&&b(1)==2)return false
        if(b(0)==0x3f&&b(1)==0xff&&(b(2) and 0xf0)==0)return false
        return true
    }
}

internal object CountryLabels {
    val iso = "AD AE AF AG AI AL AM AO AQ AR AS AT AU AW AX AZ BA BB BD BE BF BG BH BI BJ BL BM BN BO BQ BR BS BT BV BW BY BZ CA CC CD CF CG CH CI CK CL CM CN CO CR CU CV CW CX CY CZ DE DJ DK DM DO DZ EC EE EG EH ER ES ET FI FJ FK FM FO FR GA GB GD GE GF GG GH GI GL GM GN GP GQ GR GS GT GU GW GY HK HM HN HR HT HU ID IE IL IM IN IO IQ IR IS IT JE JM JO JP KE KG KH KI KM KN KP KR KW KY KZ LA LB LC LI LK LR LS LT LU LV LY MA MC MD ME MF MG MH MK ML MM MN MO MP MQ MR MS MT MU MV MW MX MY MZ NA NC NE NF NG NI NL NO NP NR NU NZ OM PA PE PF PG PH PK PL PM PN PR PS PT PW PY QA RE RO RS RU RW SA SB SC SD SE SG SH SI SJ SK SL SM SN SO SR SS ST SV SX SY SZ TC TD TF TG TH TJ TK TL TM TN TO TR TT TV TW TZ UA UG UM US UY UZ VA VC VE VG VI VN VU WF WS YE YT ZA ZM ZW".split(' ').toSet()
    private val bits=BooleanArray(26*26).apply { iso.forEach { this[(it[0]-'A')*26+(it[1]-'A')]=true } }
    fun validLetters(a:Int,b:Int)=a in 65..90&&b in 65..90&&bits[(a-65)*26+b-65]
    sealed interface Decision { data class Known(val code:String):Decision; data object Absent:Decision; data object Ambiguous:Decision }
    private val countryNames by lazy {
        val names=mutableMapOf<String,MutableSet<String>>()
        for(code in iso)for(locale in listOf(Locale.ENGLISH,Locale.forLanguageTag("ru"))){
            val n=Locale.Builder().setRegion(code).build().getDisplayCountry(locale).lowercase(Locale.ROOT).trim()
            if(n.isNotBlank()&&n!=code.lowercase(Locale.ROOT))names.getOrPut(n){mutableSetOf()}.add(code)
        }
        mapOf("usa" to "US","united states" to "US","сша" to "US","united kingdom" to "GB","uk" to "GB","великобритания" to "GB","россия" to "RU","нидерланды" to "NL","сингапур" to "SG","финляндия" to "FI","германия" to "DE").forEach{(n,c)->names.getOrPut(n){mutableSetOf()}.add(c)}
        names
    }
    private val regex by lazy { Regex("(?<![\\p{L}\\p{N}])(?:"+countryNames.keys.sortedByDescending{it.length}.joinToString("|"){Regex.escape(it)}+")(?![\\p{L}\\p{N}])") }
    fun classify(label:String):Decision {
        if(label.length>4096)return Decision.Ambiguous
        val flags=mutableSetOf<String>();var sawRegional=false;var i=0
        while(i<label.length){val first=label.codePointAt(i);i+=Character.charCount(first);if(first in 0x1f1e6..0x1f1ff){sawRegional=true;if(i<label.length){val second=label.codePointAt(i);if(second in 0x1f1e6..0x1f1ff){i+=Character.charCount(second);val c="${('A'.code+first-0x1f1e6).toChar()}${('A'.code+second-0x1f1e6).toChar()}";if(c !in iso)return Decision.Ambiguous;flags.add(c)}else return Decision.Ambiguous}else return Decision.Ambiguous}}
        if(sawRegional)return if(flags.size==1)Decision.Known(flags.first()) else Decision.Ambiguous
        val tag=Regex("^\\s*\\[?([A-Z]{2})\\]?(?=$|[\\s·/|—-])").find(label)?.groupValues?.get(1)?.takeIf{it in iso}
        if(tag!=null){val competing=Regex("[/|·—-]\\s*\\[?([A-Z]{2})\\]?(?=$|[\\s·/|—-])").findAll(label).map{it.groupValues[1]}.filter{it in iso}.toSet();return if(competing.any{it!=tag})Decision.Ambiguous else Decision.Known(tag)}
        val matches=regex.findAll(label.lowercase(Locale.ROOT)).flatMap{countryNames[it.value].orEmpty().asSequence()}.toSet()
        return when(matches.size){0->Decision.Absent;1->Decision.Known(matches.first());else->Decision.Ambiguous}
    }
    fun emoji(code:String):String=if(code in iso)String(Character.toChars(0x1f1e6+(code[0]-'A')))+String(Character.toChars(0x1f1e6+(code[1]-'A'))) else "🌐"
    fun display(code:String):String=Locale.Builder().setRegion(code).build().getDisplayCountry(if(L.current==Lang.RU)Locale.forLanguageTag("ru")else Locale.ENGLISH)
}
