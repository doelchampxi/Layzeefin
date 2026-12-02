package com.layzee.finance

/**
 * Kebijakan password file backup terenkripsi: minimum 8 karakter (keras).
 * Password dinilai lemah bila kurang dari 12 karakter atau memakai kurang
 * dari dua kelas karakter; yang lemah hanya diperingatkan, tidak ditolak,
 * karena file .lzenc bisa ditebak offline bila passwordnya mudah.
 */
object BackupPasswordPolicy {
    const val MIN_LENGTH = 8
    private const val STRONG_LENGTH = 12

    fun isAcceptable(password: String): Boolean = password.length >= MIN_LENGTH

    fun isWeak(password: String): Boolean {
        if (password.length < STRONG_LENGTH) return true
        var classes = 0
        if (password.any { it.isLowerCase() }) classes++
        if (password.any { it.isUpperCase() }) classes++
        if (password.any { it.isDigit() }) classes++
        if (password.any { !it.isLetterOrDigit() }) classes++
        return classes < 2
    }
}
