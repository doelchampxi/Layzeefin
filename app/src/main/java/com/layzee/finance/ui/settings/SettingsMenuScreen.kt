package com.layzee.finance.ui.settings

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.layzee.finance.AppLockHelper
import com.layzee.finance.CurrencyHelper
import com.layzee.finance.LocaleHelper
import com.layzee.finance.MainViewModel
import com.layzee.finance.PinSetupDialog
import com.layzee.finance.R
import com.layzee.finance.ThemeHelper
import com.layzee.finance.formatMoney
import com.layzee.finance.restartApp
import com.layzee.finance.ui.theme.layzeeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val DialogRowVerticalPadding = 10.dp
private val DialogCurrencyRowVerticalPadding = 9.dp
private val DialogSpacerWidth = 8.dp
private val DialogSymbolWidth = 44.dp

/** Skala jarak vertikal minimum beranda; di bawah ini baris terlalu rapat. */
private const val HOME_MIN_GAP_SCALE = 0.3f

/** Skala jarak maksimum di layar tinggi; di atas ini padding membengkak. */
private const val HOME_MAX_GAP_SCALE = 1.35f

/** Selisih skala terkecil yang dianggap perubahan; di bawah ini state tidak ditulis ulang. */
private const val HOME_GAP_SCALE_EPSILON = 0.01f

/**
 * Tanda tangan input skala celah beranda. Skala hanya dihitung ulang bila
 * tanda tangan berubah (ruang tersedia / ukuran font), supaya goyangan
 * pengukuran tidak menulis state tiap frame dan layar tidak flicker
 * (pola GapSignature form Catat). Mode kunci tidak masuk tanda tangan:
 * slot Ubah PIN selalu dicadangkan, jadi tinggi beranda sama di kedua
 * keadaan dan layout tidak bergeser saat PIN dihidup-matikan.
 */
private data class HomeGapSignature(val availablePx: Int, val fontScale: Float)

/** State tampilan beranda Settings (nilai + label terjemahan siap tampil). */
internal data class SettingsHomeState(
    val theme: String,
    val languageLabel: String,
    val currencyLabel: String,
    val lockMode: String,
    val accountsSummary: String,
    val categoriesSummary: String,
    val storesSummary: String,
    val dataSummary: String
)

/** Aksi beranda Settings; logika tetap di SettingsMenuScreen. */
internal data class SettingsHomeActions(
    val onThemePick: (String) -> Unit,
    val onLanguageClick: () -> Unit,
    val onCurrencyClick: () -> Unit,
    val onLockPick: (String) -> Unit,
    val onChangePinClick: () -> Unit,
    val onNavigate: (SettingsPage) -> Unit
)

/**
 * Beranda Settings revisi v2 (mockup disetujui Bang 14 Des 2026): Tampilan
 * dan Keamanan inline tanpa page sendiri, empat menu lain tetap page sendiri,
 * gaya seamless satu permukaan. Perilaku kontrol identik dengan page lama
 * (ganti tema/bahasa/mata uang = restart; mode PIN/biometrik wajib PIN dulu);
 * yang pindah hanya UI-nya.
 */
@Composable
fun SettingsMenuScreen(viewModel: MainViewModel, onNavigate: (SettingsPage) -> Unit) {
    val context = LocalContext.current
    var theme by remember { mutableStateOf(ThemeHelper.getTheme(context)) }
    var lang by remember { mutableStateOf(LocaleHelper.getLanguage(context)) }
    var currency by remember { mutableStateOf(CurrencyHelper.getCode(context)) }
    var lockMode by remember { mutableStateOf(AppLockHelper.getMode(context)) }
    var showLangDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showPinSetup by remember { mutableStateOf(false) }
    var storeCount by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        storeCount = withContext(Dispatchers.IO) { viewModel.getStoreCounts().size }
    }
    val langLabel = when (lang) {
        "id" -> stringResource(R.string.set_language_id)
        "en" -> stringResource(R.string.set_language_en)
        else -> stringResource(R.string.set_language_system)
    }
    val cur = CurrencyHelper.CURRENCIES.find { it.code == currency }
        ?: CurrencyHelper.CURRENCIES[0]
    val (catCount, tagCount) = countCategoriesAndTags(viewModel.categoryList)
    val state = SettingsHomeState(
        theme = theme,
        languageLabel = langLabel,
        currencyLabel = cur.name,
        lockMode = lockMode,
        accountsSummary = pluralStringResource(
            R.plurals.set_menu_accounts_summary,
            viewModel.accounts.size,
            viewModel.accounts.size,
            formatMoney(context, viewModel.totalBalance)
        ),
        categoriesSummary = pluralStringResource(
            R.plurals.set_menu_categories_count,
            catCount,
            catCount
        ) + " • " + pluralStringResource(
            R.plurals.set_menu_subcategories_count,
            tagCount,
            tagCount
        ),
        storesSummary = if (storeCount < 0) {
            ""
        } else {
            pluralStringResource(
                R.plurals.set_menu_stores_summary,
                storeCount,
                storeCount
            )
        },
        dataSummary = stringResource(R.string.set_backup) +
            " • " + stringResource(R.string.set_export_data)
    )
    val actions = SettingsHomeActions(
        onThemePick = { v ->
            theme = v
            ThemeHelper.setTheme(context, v)
            restartApp(context)
        },
        onLanguageClick = { showLangDialog = true },
        onCurrencyClick = { showCurrencyDialog = true },
        onLockPick = { v ->
            applyLockPick(
                context = context,
                mode = v,
                onModeChange = { lockMode = it },
                onNeedPinSetup = { showPinSetup = true }
            )
        },
        onChangePinClick = { showPinSetup = true },
        onNavigate = onNavigate
    )
    SettingsHomeContent(state = state, actions = actions)
    if (showLangDialog) {
        LanguageDialog(
            lang = lang,
            onPick = { v ->
                lang = v
                LocaleHelper.setLanguage(context, v)
                showLangDialog = false
                restartApp(context)
            },
            onDismiss = { showLangDialog = false }
        )
    }
    if (showCurrencyDialog) {
        CurrencyDialog(
            currency = currency,
            onPick = { code ->
                currency = code
                CurrencyHelper.setCode(context, code)
                showCurrencyDialog = false
                restartApp(context)
            },
            onDismiss = { showCurrencyDialog = false }
        )
    }
    if (showPinSetup) {
        PinSetupDialog(
            onDone = { pin ->
                AppLockHelper.setPin(context, pin)
                val targetMode = if (lockMode == "none" || lockMode.isBlank()) {
                    "pin"
                } else {
                    lockMode
                }
                AppLockHelper.setMode(context, targetMode)
                lockMode = targetMode
                showPinSetup = false
            },
            onDismiss = {
                showPinSetup = false
                lockMode = AppLockHelper.getMode(context)
            }
        )
    }
}

/**
 * Isi beranda Settings (stateless, supaya bisa diuji + screenshot).
 *
 * Adaptif satu layar seperti page Report (perintah Bang): menunya tetap
 * dan tidak akan memanjang, jadi beranda TIDAK bisa digeser. Tinggi alami
 * tumpukan diukur pada tahap layout, lalu semua jarak vertikal diskala
 * sekali lewat gapScale (pola form Catat) sampai pas setinggi layar:
 * layar tinggi jaraknya lega, layar pendek jaraknya menyusut sampai
 * batas minimum. Hanya bila skala sudah mentok minimum tapi isi tetap
 * tidak muat (layar sangat pendek + font sangat besar, atau landscape)
 * geser dihidupkan sebagai cadangan, supaya tidak ada menu terpotong
 * di HP mana pun. Menu dalam tetap bisa digeser seperti sebelumnya.
 */
@Composable
internal fun SettingsHomeContent(state: SettingsHomeState, actions: SettingsHomeActions) {
    val density = LocalDensity.current
    var gapScale by remember { mutableFloatStateOf(1f) }
    var scrollEnabled by remember { mutableStateOf(false) }
    var gapSignature by remember { mutableStateOf<HomeGapSignature?>(null) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val availablePx = constraints.maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), enabled = scrollEnabled)
                .padding(horizontal = HomeHorizontalPadding)
                .layout { measurable, layoutConstraints ->
                    // Ukur tumpukan pada tinggi alaminya (batas atas
                    // dilonggarkan), lalu hitung skala celah dari selisih
                    // terhadap ruang layar yang tersedia.
                    val placeable = measurable.measure(
                        layoutConstraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                    )
                    if (availablePx != Constraints.Infinity && placeable.height > 0) {
                        val signature = HomeGapSignature(
                            availablePx = availablePx,
                            fontScale = density.fontScale
                        )
                        if (signature != gapSignature) {
                            gapSignature = signature
                            val totalGapPx = with(density) {
                                HOME_TOTAL_SCALABLE_GAP_DP.dp.toPx()
                            }
                            val fixedPx = placeable.height - gapScale * totalGapPx
                            val target = ((availablePx - fixedPx) / totalGapPx)
                                .coerceIn(HOME_MIN_GAP_SCALE, HOME_MAX_GAP_SCALE)
                            if (kotlin.math.abs(target - gapScale) > HOME_GAP_SCALE_EPSILON) {
                                gapScale = target
                            }
                            // Cadangan geser hanya bila pada skala minimum
                            // pun isi masih lebih tinggi dari layar.
                            val minHeightPx = fixedPx + HOME_MIN_GAP_SCALE * totalGapPx
                            scrollEnabled = minHeightPx > availablePx
                        }
                    }
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }
        ) {
            HomeColumn(state = state, actions = actions, gapScale = gapScale)
        }
    }
}

/** Tumpukan beranda: header + Tampilan + Keamanan + empat baris navigasi. */
@Composable
private fun HomeColumn(state: SettingsHomeState, actions: SettingsHomeActions, gapScale: Float) {
    val colors = MaterialTheme.layzeeColors
    Column {
        Text(
            stringResource(R.string.set_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = colors.ink,
            modifier = Modifier.padding(
                top = HomeHeaderTopPadding * gapScale,
                bottom = HomeHeaderBottomPadding * gapScale
            )
        )
        Spacer(Modifier.height(HomeContentTopPadding * gapScale))
        AppearanceSection(state = state, actions = actions, gapScale = gapScale)
        Spacer(Modifier.height(HomeSectionSpacing * gapScale))
        SecuritySection(state = state, actions = actions, gapScale = gapScale)
        Spacer(Modifier.height(HomeNavTopSpacing * gapScale))
        HomeNavGroup(state = state, actions = actions, gapScale = gapScale)
        Spacer(Modifier.height(HomeNavGroupBottomSpacing * gapScale))
    }
}

/**
 * Terapkan pilihan mode kunci (logika lama, tidak berubah): tanpa kunci
 * langsung; PIN/biometrik langsung bila PIN sudah ada; bila belum ada PIN,
 * mode ditahan sebagai pending dan dialog setup PIN dibuka.
 */
private fun applyLockPick(
    context: Context,
    mode: String,
    onModeChange: (String) -> Unit,
    onNeedPinSetup: () -> Unit
) {
    when {
        mode == "none" -> {
            AppLockHelper.setMode(context, "none")
            onModeChange("none")
        }

        AppLockHelper.hasPin(context) -> {
            AppLockHelper.setMode(context, mode)
            onModeChange(mode)
        }

        else -> {
            onModeChange(mode)
            onNeedPinSetup()
        }
    }
}

@Composable
private fun LanguageDialog(lang: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                stringResource(R.string.set_language_pick),
                color = colors.ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                val options = listOf(
                    "system" to stringResource(R.string.set_language_system),
                    "en" to stringResource(R.string.set_language_en),
                    "id" to stringResource(R.string.set_language_id)
                )
                options.forEach { (v, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(v) }
                            .padding(vertical = DialogRowVerticalPadding),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = lang == v,
                            onClick = { onPick(v) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = colors.brand
                            )
                        )
                        Spacer(modifier = Modifier.width(DialogSpacerWidth))
                        Text(
                            label,
                            color = colors.ink,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary)
            }
        }
    )
}

@Composable
private fun CurrencyDialog(
    currency: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.layzeeColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                stringResource(R.string.set_currency_pick),
                color = colors.ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                CurrencyHelper.CURRENCIES.forEach { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(c.code) }
                            .padding(vertical = DialogCurrencyRowVerticalPadding),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currency == c.code,
                            onClick = { onPick(c.code) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = colors.brand
                            )
                        )
                        Spacer(modifier = Modifier.width(DialogSpacerWidth))
                        Text(
                            c.symbol,
                            color = colors.brand,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.width(DialogSymbolWidth)
                        )
                        Text(
                            "${c.name} (${c.code})",
                            color = colors.ink,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary)
            }
        }
    )
}
