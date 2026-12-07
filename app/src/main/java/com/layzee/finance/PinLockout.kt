package com.layzee.finance

/**
 * Kebijakan jeda sesudah PIN salah berulang: 5 kegagalan mengunci percobaan
 * selama 30 detik, naik dua kali lipat per episode, dibatasi 15 menit.
 * State murni tanpa Android supaya bisa diuji unit; penyimpanannya di prefs
 * oleh AppLockHelper, jadi memulai ulang aplikasi tidak menghindari jeda.
 */
object PinLockout {
    const val MAX_FAILED_ATTEMPTS = 5
    const val BASE_LOCKOUT_MS = 30_000L
    const val MAX_LOCKOUT_MS = 900_000L
    const val TICK_MS = 500L
    private const val SECOND_MS = 1_000L

    /** Sisa waktu untuk ditampilkan ke pengguna, dibulatkan ke atas ke detik. */
    fun remainingSecondsCeil(remainingMs: Long): Long = (remainingMs + SECOND_MS - 1) / SECOND_MS

    data class State(
        val failedAttempts: Int = 0,
        val episodes: Int = 0,
        val lockedUntilMs: Long = 0L
    )

    fun isLocked(
        state: State,
        nowMs: Long
    ): Boolean = nowMs < state.lockedUntilMs

    fun remainingMs(
        state: State,
        nowMs: Long
    ): Long = maxOf(0L, state.lockedUntilMs - nowMs)

    fun lockoutDurationMs(episode: Int): Long {
        var duration = BASE_LOCKOUT_MS
        repeat(episode.coerceAtLeast(0)) {
            duration = minOf(duration * 2, MAX_LOCKOUT_MS)
        }
        return duration
    }

    fun onFailure(
        state: State,
        nowMs: Long
    ): State {
        if (isLocked(state, nowMs)) return state
        val failed = state.failedAttempts + 1
        return if (failed >= MAX_FAILED_ATTEMPTS) {
            State(
                failedAttempts = 0,
                episodes = state.episodes + 1,
                lockedUntilMs = nowMs + lockoutDurationMs(state.episodes)
            )
        } else {
            state.copy(failedAttempts = failed)
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun onSuccess(state: State): State = State()
}

/**
 * Kapan cek PIN dijalankan selama mengetik. Hash PIN itu berat (PBKDF2
 * 120 ribu putaran) dan ceknya jalan di thread tampilan, jadi cek di
 * tengah ketikan bikin titik PIN telat muncul pada angka ke-4 dan ke-5.
 * Bila panjang PIN sudah diketahui, cek hanya berjalan di angka terakhir.
 * PIN lama yang panjangnya belum tercatat memakai pola lama (cek mulai
 * 4 angka, gagal di 6 angka); panjangnya tercatat otomatis pada
 * keberhasilan pertama, lihat AppLockHelper.checkPin.
 */
object PinCheckPolicy {
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 6

    /** PIN baru minimal 6 digit. PIN lama 4 digit tetap terverifikasi (cek hash + panjang tercatat). */
    const val MIN_NEW_PIN_LENGTH = 6

    fun shouldCheck(
        inputLength: Int,
        knownPinLength: Int
    ): Boolean = if (knownPinLength > 0) inputLength >= knownPinLength else inputLength >= MIN_PIN_LENGTH

    fun shouldFailOut(
        inputLength: Int,
        knownPinLength: Int
    ): Boolean = if (knownPinLength > 0) inputLength >= knownPinLength else inputLength >= MAX_PIN_LENGTH
}
