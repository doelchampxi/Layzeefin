package com.layzee.finance.ui.settings

import com.layzee.finance.CategoryConfig

// Derivasi ringkasan beranda Settings sebagai fungsi murni (tanpa Compose),
// supaya bisa diuji unit tanpa Robolectric.

/** Hitung (jumlah kategori, jumlah subkategori) dari daftar kategori. */
fun countCategoriesAndTags(
    categories: List<CategoryConfig>
): Pair<Int, Int> = categories.size to categories.sumOf { it.tags.size }
