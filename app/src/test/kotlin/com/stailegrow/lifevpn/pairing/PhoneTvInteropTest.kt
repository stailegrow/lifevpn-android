package com.stailegrow.lifevpn.pairing

import org.junit.Assert.*
import org.junit.Test
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Exact TV receiver source is mirrored in test-only sources, never shipped in the phone APK. */
class PhoneTvInteropTest {
    private val sub = PairingSubscription("Synthetic review", "https://example.invalid/sub/demo-only")
    private fun send(offer: PairingOffer, port: Int): PairingSendResult = PhonePairingAttempt(offer).execute(sub, { Socket() }) {
        it.connect(InetSocketAddress("127.0.0.1", port), 1_000)
    }

    @Test fun realReceiverRejectsWrongKeyThenReceivesOnceAndRefusesReplay() {
        PairingReceiver.loopbackForTest(ttlMs = 5_000).use { receiver ->
            val goodQr = receiver.offer.qrText()
            val valid = PairingProtocol.parse(goodQr)
            val wrong = PairingOffer(valid.host, valid.port, valid.sid, valid.key.copyOf().apply { this[0] = (this[0].toInt() xor 1).toByte() }, valid.expiresAt)
            val replay = PairingProtocol.parse(goodQr)
            val executor = Executors.newSingleThreadExecutor()
            try {
                val result = executor.submit<PairingReceiveResult> { receiver.await() }
                assertEquals(PairingSendResult.UNAVAILABLE, send(wrong, receiver.localPort))
                assertFalse(result.isDone)
                assertEquals(PairingSendResult.RECEIVED, send(valid, receiver.localPort))
                val received = result.get(2, TimeUnit.SECONDS) as PairingReceiveResult.Received
                assertEquals(listOf(sub), received.subscriptions)
                assertEquals(PairingSendResult.UNAVAILABLE, send(replay, receiver.localPort))
            } finally { executor.shutdownNow() }
        }
    }

    @Test fun expiredReceiverNeverAcknowledgesAndCancelledReceiverClosesListener() {
        PairingReceiver.loopbackForTest(ttlMs = 25).use { expired ->
            val qr = PairingProtocol.parse(expired.offer.qrText())
            assertEquals(PairingReceiveResult.Expired, expired.await())
            assertEquals(PairingSendResult.UNAVAILABLE, send(qr, expired.localPort))
        }
        PairingReceiver.loopbackForTest().use { cancelled ->
            val qr = PairingProtocol.parse(cancelled.offer.qrText())
            cancelled.close()
            assertEquals(PairingReceiveResult.Cancelled, cancelled.await())
            assertEquals(PairingSendResult.UNAVAILABLE, send(qr, cancelled.localPort))
        }
    }
}
