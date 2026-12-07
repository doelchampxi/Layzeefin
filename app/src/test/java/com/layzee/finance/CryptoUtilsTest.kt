package com.layzee.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Test unit murni JVM untuk enkripsi backup (AES-256-GCM + PBKDF2). */
class CryptoUtilsTest {

    @Test
    fun roundTripReturnsOriginalText() {
        val data = CryptoUtils.encrypt("{\"accounts\":[]}", "passwordku")
        assertEquals("{\"accounts\":[]}", CryptoUtils.decrypt(data, "passwordku"))
    }

    @Test
    fun roundTripHandlesUnicodeAndEmpty() {
        val data = CryptoUtils.encrypt("Tabungan € Rp 2.420.000", "katasandi")
        assertEquals("Tabungan € Rp 2.420.000", CryptoUtils.decrypt(data, "katasandi"))
        val empty = CryptoUtils.encrypt("", "katasandi")
        assertEquals("", CryptoUtils.decrypt(empty, "katasandi"))
    }

    @Test
    fun encryptedOutputIsRecognized() {
        val data = CryptoUtils.encrypt("isi", "pw")
        assertTrue(CryptoUtils.isEncryptedBackup(data))
        assertFalse(CryptoUtils.isEncryptedBackup("{\"plain\":true}".toByteArray()))
        assertFalse(CryptoUtils.isEncryptedBackup(ByteArray(0)))
    }

    @Test
    fun wrongPasswordFails() {
        val data = CryptoUtils.encrypt("rahasia", "benar")
        assertThrows(Exception::class.java) { CryptoUtils.decrypt(data, "salah") }
    }

    @Test
    fun truncatedEncryptedFileFailsDecryption() {
        val data = CryptoUtils.encrypt("rahasia", "benar")
        val cut = data.copyOfRange(0, 20)
        assertThrows(Exception::class.java) { CryptoUtils.decrypt(cut, "benar") }
    }

    @Test
    fun minEncryptedSizeIsHeaderPlusTag() {
        assertEquals(48, CryptoUtils.MIN_ENCRYPTED_SIZE)
    }

    @Test
    fun tamperedCiphertextFails() {
        val data = CryptoUtils.encrypt("rahasia", "benar")
        val tampered = data.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex] + 1).toByte()
        assertThrows(Exception::class.java) { CryptoUtils.decrypt(tampered, "benar") }
    }

    @Test
    fun decryptRejectsNonBackupData() {
        assertThrows(IllegalArgumentException::class.java) {
            CryptoUtils.decrypt("bukan backup".toByteArray(), "pw")
        }
    }

    @Test
    fun sameInputEncryptsDifferentlyEachTime() {
        val a = CryptoUtils.encrypt("sama", "pw")
        val b = CryptoUtils.encrypt("sama", "pw")
        assertFalse(a.contentEquals(b))
        assertEquals("sama", CryptoUtils.decrypt(a, "pw"))
        assertEquals("sama", CryptoUtils.decrypt(b, "pw"))
    }
}
