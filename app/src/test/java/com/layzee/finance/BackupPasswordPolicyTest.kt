package com.layzee.finance

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPasswordPolicyTest {
    @Test
    fun `password di bawah 8 karakter ditolak`() {
        assertFalse(BackupPasswordPolicy.isAcceptable("1234567"))
        assertFalse(BackupPasswordPolicy.isAcceptable("abcd"))
        assertFalse(BackupPasswordPolicy.isAcceptable(""))
    }

    @Test
    fun `password 8 karakter atau lebih diterima`() {
        assertTrue(BackupPasswordPolicy.isAcceptable("12345678"))
        assertTrue(BackupPasswordPolicy.isAcceptable("kata-sandi-baru"))
    }

    @Test
    fun `password pendek dari 12 karakter dinilai lemah`() {
        assertTrue(BackupPasswordPolicy.isWeak("abcd1234"))
        assertTrue(BackupPasswordPolicy.isWeak("Abcd123!"))
    }

    @Test
    fun `password panjang satu kelas karakter dinilai lemah`() {
        assertTrue(BackupPasswordPolicy.isWeak("abcdefghijkl"))
        assertTrue(BackupPasswordPolicy.isWeak("123456789012"))
    }

    @Test
    fun `password panjang multi kelas dinilai tidak lemah`() {
        assertFalse(BackupPasswordPolicy.isWeak("Abcd1234!xyz"))
        assertFalse(BackupPasswordPolicy.isWeak("kucingOren2026"))
    }
}
