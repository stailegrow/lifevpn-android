package com.stailegrow.lifevpn.pairing

import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** RECEIVED means only an authenticated transport receipt, not TV approval/import. */
internal enum class PairingSendResult { RECEIVED, EXPIRED, INVALID_SUBSCRIPTION, ALREADY_USED, CANCELLED, UNAVAILABLE }

/** A scanned offer can be used once. QR key stays in memory only, is erased when
 * this attempt ends, and is never placed in a log, URL browser, or saved state.
 * The caller alone supplies a vetted concrete LAN socket/connection. */
internal class PhonePairingAttempt(
    private val offer: PairingOffer,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val monotonicClock: () -> Long = System::nanoTime,
) {
    private val used = AtomicBoolean(false)
    private val cancelled = AtomicBoolean(false)
    private val socketRef = AtomicReference<Socket?>(null)
    private val deadlineNanos = monotonicClock() + TimeUnit.MILLISECONDS.toNanos(
        (offer.expiresAt - wallClock()).coerceIn(0L, PairingProtocol.TTL_MS),
    )

    val host: String get() = offer.host
    val port: Int get() = offer.port

    fun remainingMillis(): Long = minOf(
        offer.expiresAt - wallClock(),
        TimeUnit.NANOSECONDS.toMillis(deadlineNanos - monotonicClock()),
    ).coerceAtLeast(0L)

    fun cancel() {
        cancelled.set(true)
        runCatching { socketRef.getAndSet(null)?.close() }
        // If a worker has not claimed it yet, prevent it from ever running.
        if (used.compareAndSet(false, true)) offer.key.fill(0)
    }

    fun execute(
        subscription: PairingSubscription,
        openSocket: () -> Socket,
        connect: (Socket) -> Unit,
    ): PairingSendResult {
        if (cancelled.get()) return PairingSendResult.CANCELLED
        if (!used.compareAndSet(false, true)) return if (cancelled.get()) PairingSendResult.CANCELLED else PairingSendResult.ALREADY_USED
        try {
            if (remainingMillis() <= 0L) return PairingSendResult.EXPIRED
            if (!PairingProtocol.validSubscription(subscription)) return PairingSendResult.INVALID_SUBSCRIPTION
            if (cancelled.get()) return PairingSendResult.CANCELLED
            // Encrypt before opening the connection. No subscription data is ever
            // sent as plaintext or placed in the QR or transport destination.
            val frame = PairingProtocol.encodeRequest(offer, listOf(subscription))
            if (remainingMillis() <= 0L) return PairingSendResult.EXPIRED
            if (cancelled.get()) return PairingSendResult.CANCELLED
            openSocket().use { socket ->
                socketRef.set(socket)
                if (cancelled.get()) return PairingSendResult.CANCELLED
                connect(socket)
                if (remainingMillis() <= 0L) return PairingSendResult.EXPIRED
                if (cancelled.get()) return PairingSendResult.CANCELLED
                socket.soTimeout = minOf(remainingMillis().coerceAtLeast(1L), 5_000L).toInt()
                PairingProtocol.writeFrame(socket.getOutputStream(), frame)
                val ack = PairingProtocol.readFrame(socket.getInputStream())
                if (cancelled.get()) return PairingSendResult.CANCELLED
                if (!PairingProtocol.decodeAck(offer, ack)) return PairingSendResult.UNAVAILABLE
                return PairingSendResult.RECEIVED
            }
        } catch (_: Exception) {
            // Exception messages can contain a QR or URL. Never return or log them.
            return when {
                cancelled.get() -> PairingSendResult.CANCELLED
                remainingMillis() <= 0L -> PairingSendResult.EXPIRED
                else -> PairingSendResult.UNAVAILABLE
            }
        } finally {
            socketRef.set(null)
            offer.key.fill(0)
        }
    }
}
