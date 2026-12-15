package com.layzee.finance

import com.layzee.finance.ui.settings.countCategoriesAndTags
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsSummariesTest {

    @Test
    fun countCategoriesAndTags_empty_isZeroZero() {
        assertEquals(0 to 0, countCategoriesAndTags(emptyList()))
    }

    @Test
    fun countCategoriesAndTags_categoryWithoutTags() {
        val cats = listOf(CategoryConfig(name = "Gaji", type = "Pemasukan", tags = listOf()))
        assertEquals(1 to 0, countCategoriesAndTags(cats))
    }

    @Test
    fun countCategoriesAndTags_mixed() {
        val cats = listOf(
            CategoryConfig(
                name = "Makanan",
                type = "Pengeluaran",
                tags = listOf(Tag(name = "Nasi"), Tag(name = "Mie"))
            ),
            CategoryConfig(
                name = "Transport",
                type = "Pengeluaran",
                tags = listOf(Tag(name = "Bensin"))
            ),
            CategoryConfig(name = "Gaji", type = "Pemasukan", tags = listOf())
        )
        assertEquals(3 to 3, countCategoriesAndTags(cats))
    }
}
