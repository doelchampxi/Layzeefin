package com.layzee.finance

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.layzee.finance.ui.settings.SettingsAccountsScreen
import com.layzee.finance.ui.settings.SettingsCategoriesScreen
import com.layzee.finance.ui.settings.SettingsDataScreen
import com.layzee.finance.ui.settings.SettingsMenuScreen
import com.layzee.finance.ui.settings.SettingsPage
import com.layzee.finance.ui.settings.SettingsStoresScreen

/**
 * Shell Settings: beranda (Tampilan + Keamanan inline, revisi v2) + 4 sub-menu.
 * State lintas layar yang tinggal di sini hanya halaman aktif + gate verifikasi
 * sensitif; semua state lain tinggal di layar masing-masing (plan 18 §4.1).
 * Isi ada di ui/settings/: SettingsCommon, SettingsMenuScreen,
 * SettingsHomeSections, SettingsAccountsScreen, SettingsCategoriesScreen,
 * SettingsStoresScreen, SettingsDataScreen, SettingsSummaries.
 */
@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    var settingsPage by remember { mutableStateOf(SettingsPage.Menu) }
    var pendingAuthAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Gate: ubahan sensitif butuh verifikasi sekali per sesi jika kunci aktif
    fun gateSensitive(action: () -> Unit) {
        if (AppLockHelper.getMode(context) == "none" || SettingsAuth.authed) {
            action()
        } else {
            pendingAuthAction = action
        }
    }

    // Tombol back sistem di sub-menu kembali ke beranda, bukan keluar aplikasi.
    BackHandler(enabled = settingsPage != SettingsPage.Menu) {
        settingsPage = SettingsPage.Menu
    }

    when (settingsPage) {
        SettingsPage.Menu -> SettingsMenuScreen(
            viewModel = viewModel,
            onNavigate = { settingsPage = it }
        )

        SettingsPage.Accounts -> SettingsAccountsScreen(
            viewModel = viewModel,
            gateSensitive = ::gateSensitive,
            onBack = { settingsPage = SettingsPage.Menu }
        )

        SettingsPage.Categories -> SettingsCategoriesScreen(
            viewModel = viewModel,
            gateSensitive = ::gateSensitive,
            onBack = { settingsPage = SettingsPage.Menu }
        )

        SettingsPage.Stores -> SettingsStoresScreen(
            viewModel = viewModel,
            onBack = { settingsPage = SettingsPage.Menu }
        )

        SettingsPage.Data -> SettingsDataScreen(
            viewModel = viewModel,
            gateSensitive = ::gateSensitive,
            onBack = { settingsPage = SettingsPage.Menu }
        )
    }

    if (pendingAuthAction != null) {
        SettingsAuthDialog(
            onAuthed = {
                SettingsAuth.authed = true
                val a = pendingAuthAction
                pendingAuthAction = null
                a?.invoke()
            },
            onDismiss = { pendingAuthAction = null }
        )
    }
}
