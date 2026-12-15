package com.layzee.finance.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.layzee.finance.R
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import java.util.Locale

// Dimensi beranda Settings revisi v2 (mockup disetujui Bang 14 Des 2026):
// satu permukaan kontinu, tanpa kartu, tanpa kotak ikon, hairline tipis.
// Panel footer versi dihapus atas perintah Bang (memotong baris Data &
// Backup); ruangnya dikembalikan ke spacing antar seksi supaya layar tetap
// terisi wajar dan keempat baris navigasi terlihat penuh.
internal val HomeHorizontalPadding = 24.dp
internal val HomeHeaderTopPadding = 16.dp
internal val HomeHeaderBottomPadding = 6.dp
internal val HomeContentTopPadding = 14.dp
internal val HomeSectionSpacing = 36.dp

/**
 * Jarak seksi Keamanan ke grup navigasi. Lebih ringkas dari jarak antar
 * seksi lain (36dp): di atasnya ada slot Ubah PIN permanen, jadi jarak
 * ini ikut menentukan besar lubang kosong saat kunci mati. Dipaskan
 * supaya lubang itu terasa seperti jarak seksi yang wajar, bukan
 * kekosongan besar (keputusan Bang 15 Des 2026).
 */
internal val HomeNavTopSpacing = 14.dp
internal val HomeNavGroupBottomSpacing = 20.dp

/**
 * Total ruang vertikal beranda yang diskala gapScale pada skala 1 (dp):
 * padding header 22 + spacer antar blok 84 + label/spacer/baris nilai
 * Tampilan 91 + Keamanan 29 + padding baris navigasi 104 + jarak ringkasan
 * 8 + padding vertikal dua segmented control 60. Angka ini WAJIB sama
 * dengan jumlah semua padding/spacer vertikal yang dikalikan gapScale di
 * file ini dan SettingsMenuScreen, karena dari sinilah skala adaptif
 * dihitung (pola adaptiveGapScale form Catat). Baris Ubah PIN tingginya
 * tetap (tidak diskala), jadi tidak masuk hitungan ini.
 */
internal const val HOME_TOTAL_SCALABLE_GAP_DP = 398f
private val SectionLabelBottomSpacing = 16.dp
private val FieldLabelBottomSpacing = 11.dp
private val StackTopSpacing = 8.dp
private val PinSlotTopSpacing = 2.dp

/** Tinggi tetap baris Ubah PIN: ringkas, tidak ikut membengkak gapScale. */
private val ChangePinRowHeight = 42.dp
private val SegmentedContainerPadding = 4.dp
private val SegmentedGap = 4.dp
private val SegmentedOptionVerticalPadding = 11.dp
private val ValueRowVerticalPadding = 14.dp
private val ValueChevronGap = 6.dp
private val NavRowVerticalPadding = 13.dp
private val NavIconSize = 24.dp
private val NavIconGap = 16.dp
private val ChevronSize = 20.dp
private val SummaryTopSpacing = 2.dp
private val SectionLabelFontSize = 11.5.sp
private val SectionLabelLetterSpacing = 1.6.sp
private val FieldFontSize = 15.5.sp
private val SegmentFontSize = 13.5.sp
private val ValueFontSize = 14.sp
private val SummaryFontSize = 13.sp
private const val PILL_PERCENT = 50
private const val HAIRLINE_ALPHA = 0.5f

/** Seksi Tampilan inline di beranda: tema (segmented), bahasa, mata uang. */
@Composable
internal fun AppearanceSection(state: SettingsHomeState, actions: SettingsHomeActions, gapScale: Float) {
    Column {
        HomeSectionLabel(stringResource(R.string.set_section_appearance), gapScale)
        HomeFieldLabel(stringResource(R.string.set_theme), gapScale)
        SegmentedControl(
            options = listOf(
                "system" to stringResource(R.string.set_theme_system),
                "light" to stringResource(R.string.set_theme_light),
                "dark" to stringResource(R.string.set_theme_dark)
            ),
            selected = state.theme,
            onPick = actions.onThemePick,
            gapScale = gapScale
        )
        Spacer(Modifier.height(StackTopSpacing * gapScale))
        HomeValueRow(
            label = stringResource(R.string.set_language),
            value = state.languageLabel,
            onClick = actions.onLanguageClick,
            gapScale = gapScale
        )
        HomeHairline()
        HomeValueRow(
            label = stringResource(R.string.set_currency),
            value = state.currencyLabel,
            onClick = actions.onCurrencyClick,
            gapScale = gapScale
        )
    }
}

/** Seksi Keamanan inline di beranda: mode kunci (segmented) + Ubah PIN. */
@Composable
internal fun SecuritySection(state: SettingsHomeState, actions: SettingsHomeActions, gapScale: Float) {
    Column {
        HomeSectionLabel(stringResource(R.string.set_section_security), gapScale)
        HomeFieldLabel(stringResource(R.string.set_lock), gapScale)
        SegmentedControl(
            options = listOf(
                "none" to stringResource(R.string.set_lock_none),
                "pin" to stringResource(R.string.set_lock_pin),
                "biometric" to stringResource(R.string.set_lock_biometric)
            ),
            selected = state.lockMode,
            onPick = actions.onLockPick,
            gapScale = gapScale
        )
        Spacer(Modifier.height(PinSlotTopSpacing * gapScale))
        // Slot Ubah PIN SELALU dicadangkan setinggi barisnya (perintah Bang):
        // kunci mati = baris yang sama dirender tak terlihat dan tak bisa
        // diklik, kunci hidup = barisnya tampil di slot yang sama. Tinggi
        // dan posisi semua menu di bawahnya tidak pernah bergeser saat
        // PIN dihidup-matikan, dan beranda tetap pas satu layar. Barisnya
        // ringkas bertinggi tetap supaya lubang kosong saat kunci mati
        // tidak tampak berlebihan di layar tinggi.
        val lockActive = state.lockMode != "none"
        ChangePinRow(
            label = stringResource(R.string.set_lock_change_pin),
            onClick = actions.onChangePinClick,
            visible = lockActive
        )
    }
}

/** Empat baris navigasi yang tetap page sendiri, ringkasan live. */
@Composable
internal fun HomeNavGroup(state: SettingsHomeState, actions: SettingsHomeActions, gapScale: Float) {
    Column {
        HomeNavRow(
            icon = PhosphorIcons.Wallet,
            title = stringResource(R.string.set_accounts),
            summary = state.accountsSummary,
            onClick = { actions.onNavigate(SettingsPage.Accounts) },
            gapScale = gapScale
        )
        HomeHairline()
        HomeNavRow(
            icon = PhosphorIcons.List,
            title = stringResource(R.string.set_categories),
            summary = state.categoriesSummary,
            onClick = { actions.onNavigate(SettingsPage.Categories) },
            gapScale = gapScale
        )
        HomeHairline()
        HomeNavRow(
            icon = PhosphorIcons.Store,
            title = stringResource(R.string.set_stores),
            summary = state.storesSummary,
            onClick = { actions.onNavigate(SettingsPage.Stores) },
            gapScale = gapScale
        )
        HomeHairline()
        HomeNavRow(
            icon = PhosphorIcons.Backup,
            title = stringResource(R.string.set_menu_data_backup),
            summary = state.dataSummary,
            onClick = { actions.onNavigate(SettingsPage.Data) },
            gapScale = gapScale
        )
    }
}

/** Label seksi kecil uppercase (TAMPILAN / KEAMANAN). */
@Composable
private fun HomeSectionLabel(title: String, gapScale: Float) {
    val colors = MaterialTheme.layzeeColors
    Text(
        title.uppercase(Locale.ROOT),
        fontSize = SectionLabelFontSize,
        fontWeight = FontWeight.Bold,
        letterSpacing = SectionLabelLetterSpacing,
        color = colors.inkSecondary,
        modifier = Modifier.padding(bottom = SectionLabelBottomSpacing * gapScale)
    )
}

/** Label field di atas segmented control (Tema / Kunci Aplikasi). */
@Composable
private fun HomeFieldLabel(title: String, gapScale: Float) {
    val colors = MaterialTheme.layzeeColors
    Text(
        title,
        fontSize = FieldFontSize,
        fontWeight = FontWeight.Medium,
        color = colors.ink,
        modifier = Modifier.padding(bottom = FieldLabelBottomSpacing * gapScale)
    )
}

/** Segmented control pil: wadah surfaceSoft, segmen terpilih brand. */
@Composable
private fun SegmentedControl(
    options: List<Pair<String, String>>,
    selected: String,
    onPick: (String) -> Unit,
    gapScale: Float
) {
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceSoft, RoundedCornerShape(percent = PILL_PERCENT))
            .padding(horizontal = SegmentedContainerPadding, vertical = SegmentedContainerPadding * gapScale),
        horizontalArrangement = Arrangement.spacedBy(SegmentedGap)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(percent = PILL_PERCENT))
                    .background(if (isSelected) colors.brand else Color.Transparent)
                    .clickable { onPick(value) }
                    .padding(vertical = SegmentedOptionVerticalPadding * gapScale),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = SegmentFontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) colors.selectedFg else colors.inkSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Baris Ubah PIN di slot permanennya: tinggi tetap dan ringkas, tidak
 * diskala gapScale. Kunci mati = tak terlihat, tak bisa diklik, dan
 * semantics dibersihkan; kunci hidup = tampil di slot yang sama persis.
 */
@Composable
private fun ChangePinRow(label: String, onClick: () -> Unit, visible: Boolean) {
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChangePinRowHeight)
            .then(if (visible) Modifier else Modifier.alpha(0f).clearAndSetSemantics { })
            .clickable(enabled = visible, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = FieldFontSize,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Icon(
            PhosphorIcons.ChevronRight,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(ChevronSize)
        )
    }
}

/** Baris nilai inline: label kiri, nilai + chevron kanan, tanpa kotak ikon. */
@Composable
private fun HomeValueRow(
    label: String,
    value: String?,
    onClick: () -> Unit,
    gapScale: Float
) {
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = ValueRowVerticalPadding * gapScale),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = FieldFontSize,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        if (value != null) {
            Text(
                value,
                fontSize = ValueFontSize,
                color = colors.inkSecondary,
                maxLines = 1
            )
            Spacer(Modifier.width(ValueChevronGap))
        }
        Icon(
            PhosphorIcons.ChevronRight,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(ChevronSize)
        )
    }
}

/** Baris navigasi seamless: glif polos muted, judul + ringkasan, chevron. */
@Composable
private fun HomeNavRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    gapScale: Float
) {
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = NavRowVerticalPadding * gapScale),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(NavIconSize)
        )
        Spacer(Modifier.width(NavIconGap))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = FieldFontSize,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                maxLines = 1
            )
            Text(
                summary,
                fontSize = SummaryFontSize,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = SummaryTopSpacing * gapScale),
                maxLines = 1
            )
        }
        Icon(
            PhosphorIcons.ChevronRight,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(ChevronSize)
        )
    }
}

/** Garis pemisah sangat tipis antar baris segrup. */
@Composable
private fun HomeHairline() {
    val colors = MaterialTheme.layzeeColors
    HorizontalDivider(color = colors.border.copy(alpha = HAIRLINE_ALPHA))
}
