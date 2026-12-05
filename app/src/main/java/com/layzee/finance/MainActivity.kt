package com.layzee.finance

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.layzee.finance.ui.components.LayzeeBottomBar
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import java.util.*

class MainActivity : FragmentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Hash PIN format lama tidak lagi diterima: bersihkan paksa supaya
        // pemilik membuat PIN baru, bukan terkunci selamanya.
        if (AppLockHelper.hasLegacyPin(this)) AppLockHelper.clearPin(this)
        // Sisa berkas ekspor teks biasa di cache dibersihkan tiap start.
        Thread { clearExportCache(this) }.start()
        // FIX: baca mode kunci SEBELUM komposisi pertama — cegah PIN flash sekilas
        LockState.locked = AppLockHelper.getMode(this) != "none"
        enableEdgeToEdge()
        setContent {
            // FIX: teruskan pilihan tema user (system/light/dark) ke MaterialTheme
            val dark = ThemeHelper.isDarkTheme(applicationContext)
            LayzeeFinanceTheme(darkTheme = dark) { MainApp() }
        }
    }

    // Kunci saat kembali dari background (dengan jeda 60 detik)
    private var lastPause = 0L
    override fun onPause() {
        super.onPause()
        lastPause = System.currentTimeMillis()
    }
    override fun onResume() {
        super.onResume()
        if (AppLockHelper.getMode(this) != "none" && System.currentTimeMillis() - lastPause > 60_000) {
            LockState.locked = true
            SettingsAuth.authed = false // sesi verifikasi Settings ikut hangus saat dikunci
        }
    }
}

/** State kunci global (sederhana, tanpa ViewModel). Diinisialisasi di onCreate. */
object LockState {
    var locked by mutableStateOf(false)
}

/** Status verifikasi sekali-per-sesi untuk ubahan sensitif di Settings. Hangus saat aplikasi dikunci. */
object SettingsAuth {
    var authed by mutableStateOf(false)
}

@Composable
fun MainApp(viewModel: MainViewModel = viewModel()) {
    val ctx = LocalContext.current

    if (LockState.locked) {
        LockScreen(
            onUnlocked = { LockState.locked = false }
        )
        return
    }

    var currentScreen by remember { mutableIntStateOf(0) }
    val isDark = ThemeHelper.isDarkTheme(ctx)

    // Latar root mengikuti design system (layzeeColors)
    val bgColor = MaterialTheme.layzeeColors.background

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = bgColor) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                // MULTI-BAHASA: Mengambil teks dari strings.xml
                val screens = listOf(
                    stringResource(R.string.nav_record),
                    stringResource(R.string.nav_savings),
                    stringResource(R.string.nav_debt),
                    stringResource(R.string.nav_report),
                    stringResource(R.string.nav_settings)
                )
                LayzeeBottomBar(
                    currentIndex = currentScreen,
                    labels = screens,
                    onSelect = { currentScreen = it }
                )
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                when (currentScreen) {
                    0 -> HomeScreen(viewModel)
                    1 -> SavingsScreen(viewModel)
                    2 -> DebtScreen(viewModel)
                    3 -> ReportScreen(viewModel)
                    4 -> SettingsScreen(viewModel)
                }
                // DEBUG ONLY: overlay nilai pengukuran live buat lacak flicker Home.
                if (BuildConfig.DEBUG) FlickerDebugOverlay(Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

/** DEBUG ONLY: strip angka pengukuran live (gapScale, compact, tinggi) di atas layar. */
@Composable
private fun FlickerDebugOverlay(modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    Text(
        text = "DBG g=${"%.2f".format(FlickerDebug.gapScale)}" +
            " c=${if (FlickerDebug.compact) 1 else 0}" +
            " av=${(FlickerDebug.availPx / density).toInt()}" +
            " nat=${(FlickerDebug.naturalPx / density).toInt()}" +
            " w=${FlickerDebug.scaleWrites} t=${FlickerDebug.compactToggles}",
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
