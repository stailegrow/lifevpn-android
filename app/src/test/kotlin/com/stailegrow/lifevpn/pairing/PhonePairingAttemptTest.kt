package com.stailegrow.lifevpn.pairing

import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class PhonePairingAttemptTest {
    private val fakeSubscription = PairingSubscription("Test subscription", "https://example.invalid/sub/synthetic-only")
    private val loopback = InetAddress.getLoopbackAddress()

    @Test fun encryptedRequestAndAuthenticatedAckOnlyOnce() {
        ServerSocket(0, 1, loopback).use { listener ->
            val offer = PairingProtocol.create("192.168.10.2", listener.localPort)
            val receiverOffer = PairingProtocol.parse(offer.qrText()) // independent QR key buffer
            val executor = Executors.newSingleThreadExecutor()
            try {
                val server = executor.submit {
                    listener.accept().use { socket ->
                        socket.soTimeout = 2_000
                        val frame = PairingProtocol.readFrame(socket.getInputStream())
                        assertFalse(frame.toString(Charsets.UTF_8).contains(fakeSubscription.url))
                        assertEquals(listOf(fakeSubscription), PairingProtocol.decodeRequest(receiverOffer, frame))
                        PairingProtocol.writeFrame(socket.getOutputStream(), PairingProtocol.encodeAck(receiverOffer))
                    }
                }
                val opens = AtomicInteger()
                val attempt = PhonePairingAttempt(offer)
                fun run() = attempt.execute(fakeSubscription, { opens.incrementAndGet(); Socket() }) {
                    it.connect(InetSocketAddress(loopback, listener.localPort), 1_000)
                }
                assertEquals(PairingSendResult.RECEIVED, run())
                assertEquals(PairingSendResult.ALREADY_USED, run())
                assertEquals(1, opens.get())
                server.get(3, TimeUnit.SECONDS)
            } finally { executor.shutdownNow() }
        }
    }

    @Test fun forgedAckDoesNotReportReceived() {
        ServerSocket(0, 1, loopback).use { listener ->
            val offer = PairingProtocol.create("192.168.10.2", listener.localPort)
            val receiverOffer = PairingProtocol.parse(offer.qrText())
            val wrongOffer = PairingProtocol.create("192.168.10.2", listener.localPort)
            val executor = Executors.newSingleThreadExecutor()
            try {
                val server = executor.submit {
                    listener.accept().use { socket ->
                        socket.soTimeout = 2_000
                        assertEquals(listOf(fakeSubscription), PairingProtocol.decodeRequest(receiverOffer, PairingProtocol.readFrame(socket.getInputStream())))
                        PairingProtocol.writeFrame(socket.getOutputStream(), PairingProtocol.encodeAck(wrongOffer))
                    }
                }
                assertEquals(PairingSendResult.UNAVAILABLE, PhonePairingAttempt(offer).execute(fakeSubscription, { Socket() }) {
                    it.connect(InetSocketAddress(loopback, listener.localPort), 1_000)
                })
                server.get(3, TimeUnit.SECONDS)
            } finally { executor.shutdownNow() }
        }
    }

    @Test fun expiredOrCancelledOrInvalidDoesNotOpenAnySocket() {
        val opens = AtomicInteger()
        fun attemptWithClock(offer: PairingOffer, now: Long) = PhonePairingAttempt(offer, wallClock = { now })
        fun run(attempt: PhonePairingAttempt, subscription: PairingSubscription = fakeSubscription) = attempt.execute(subscription, { opens.incrementAndGet(); Socket() }) { fail("must not connect") }
        val expired = PairingProtocol.create("192.168.1.2", 20000, now = 100L)
        assertEquals(PairingSendResult.EXPIRED, run(attemptWithClock(expired, expired.expiresAt + 1)))
        val cancelled = PhonePairingAttempt(PairingProtocol.create("192.168.1.2", 20000))
        cancelled.cancel()
        assertEquals(PairingSendResult.CANCELLED, run(cancelled))
        val invalid = PhonePairingAttempt(PairingProtocol.create("192.168.1.2", 20000))
        assertEquals(PairingSendResult.INVALID_SUBSCRIPTION, run(invalid, PairingSubscription("Bad", "file:///private.txt")))
        assertEquals(0, opens.get())
    }

    @Test fun cancellationClosesActiveSocketWithoutWaitingForAck() {
        ServerSocket(0, 1, loopback).use { listener ->
            val offer = PairingProtocol.create("192.168.10.2", listener.localPort)
            val executor = Executors.newFixedThreadPool(2)
            val received = CountDownLatch(1)
            try {
                val server = executor.submit<Int> {
                    listener.accept().use { socket ->
                        socket.soTimeout = 3_000
                        PairingProtocol.readFrame(socket.getInputStream())
                        received.countDown()
                        socket.getInputStream().read()
                    }
                }
                val attempt = PhonePairingAttempt(offer)
                val sender = executor.submit<PairingSendResult> {
                    attempt.execute(fakeSubscription, { Socket() }) { it.connect(InetSocketAddress(loopback, listener.localPort), 1_000) }
                }
                assertTrue(received.await(2, TimeUnit.SECONDS))
                attempt.cancel()
                assertEquals(PairingSendResult.CANCELLED, sender.get(1, TimeUnit.SECONDS))
                assertEquals(-1, server.get(1, TimeUnit.SECONDS))
            } finally { executor.shutdownNow() }
        }
    }
}
