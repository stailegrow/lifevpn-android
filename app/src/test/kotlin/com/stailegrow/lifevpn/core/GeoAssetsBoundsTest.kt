package com.stailegrow.lifevpn.core
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test
class GeoAssetsBoundsTest {
    @Test fun exactSizeIsAcceptedAndExcessIsRejected() {
        val output = ByteArrayOutputStream()
        GeoAssets.copyBounded(ByteArrayInputStream(byteArrayOf(1,2,3)),output,3)
        assertArrayEquals(byteArrayOf(1,2,3),output.toByteArray())
        try { GeoAssets.copyBounded(ByteArrayInputStream(byteArrayOf(1,2,3,4)),ByteArrayOutputStream(),3); fail("Excess accepted") }
        catch (_: GeoAssets.FetchException) { }
    }
}
