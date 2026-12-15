package com.layzee.finance

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Turunkan tree URI folder dari URI dokumen (rencana 20 §4.3.2). */
@RunWith(RobolectricTestRunner::class)
class FolderDerivationTest {

    @Test
    fun systemProviderDocumentDerivesParentTree() {
        val doc = Uri.parse(
            "content://com.android.externalstorage.documents" +
                "/document/primary%3ADocuments%2FLayzeefin%2Fbackup.lzenc"
        )
        val tree = deriveFolderTreeUri(doc)
        assertEquals(
            "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FLayzeefin",
            tree.toString()
        )
    }

    @Test
    fun documentAtRootHasNoParent() {
        val doc = Uri.parse("content://com.android.externalstorage.documents/document/primary%3Abackup.lzenc")
        assertNull(deriveFolderTreeUri(doc))
    }

    @Test
    fun foreignProviderWithoutSlashReturnsNull() {
        val doc = Uri.parse("content://com.example.provider/document/abc123")
        assertNull(deriveFolderTreeUri(doc))
    }
}
