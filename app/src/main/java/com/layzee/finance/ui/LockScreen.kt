package com.layzee.finance

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import kotlinx.coroutines.delay

/** Dialog atur PIN baru (2x input). */
@Composable
fun PinSetupDialog(onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var step by remember { mutableIntStateOf(0) } // 0 = baru, 1 = ulangi
    var first by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink

    fun confirm() {
        if (input.length < PinCheckPolicy.MIN_NEW_PIN_LENGTH) return
        if (step == 0) {
            first = input
            input = ""
            step = 1
            error = ""
        } else {
            if (input == first) {
                onDone(input)
            } else {
                error = ctx.getString(R.string.set_lock_mismatch)
                input = ""
                step = 0
                first = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        title = { Text(stringResource(R.string.set_lock_set_pin), color = textColor, fontWeight = FontWeight.Bold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(if (step == 0) stringResource(R.string.set_lock_new_pin) else stringResource(R.string.set_lock_repeat_pin), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(12.dp))
                PinDots(input.length)
                if (error.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(error, color = colors.brand, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(12.dp))
                PinPad(
                    onDigit = { d ->
                        if (input.length < 6) {
                            input += d
                            error = ""
                        }
                    },
                    onBack = { if (input.isNotEmpty()) input = input.dropLast(1) },
                    onConfirm = ::confirm,
                    confirmEnabled = input.length >= PinCheckPolicy.MIN_NEW_PIN_LENGTH
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}

/** Keypad angka untuk PIN — kontras aman di light & dark mode. */
@Composable
fun PinPad(onDigit: (String) -> Unit, onBack: () -> Unit, onConfirm: (() -> Unit)? = null, confirmEnabled: Boolean = false) {
    val colors = MaterialTheme.layzeeColors
    val btnBg = colors.surfaceSoft
    val textColor = colors.ink
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { d ->
                    Box(modifier = Modifier.size(60.dp).background(btnBg, CircleShape).clickable { onDigit(d) }, contentAlignment = Alignment.Center) {
                        Text(d, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = textColor)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(60.dp).clickable { onBack() }, contentAlignment = Alignment.Center) {
                Icon(PhosphorIcons.Backspace, contentDescription = null, tint = colors.inkSecondary)
            }
            Box(modifier = Modifier.size(60.dp).background(btnBg, CircleShape).clickable { onDigit("0") }, contentAlignment = Alignment.Center) {
                Text("0", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = textColor)
            }
            if (onConfirm != null) {
                Box(modifier = Modifier.size(60.dp).background(if (confirmEnabled) colors.brand else colors.border, CircleShape).clickable(enabled = confirmEnabled) { onConfirm() }, contentAlignment = Alignment.Center) {
                    Icon(PhosphorIcons.Check, contentDescription = null, tint = if (confirmEnabled) colors.selectedFg else colors.inkSecondary)
                }
            } else {
                Spacer(modifier = Modifier.size(60.dp))
            }
        }
    }
}

/** Layar kunci aplikasi (PIN + opsi sidik jari). */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var lockRemainingMs by rememberLockRemainingMsState()
    val mode = remember { AppLockHelper.getMode(ctx) }

    fun tryBio() {
        val act = ctx as? FragmentActivity ?: return
        val prompt = BiometricPrompt(
            act,
            ContextCompat.getMainExecutor(ctx),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(ctx.getString(R.string.set_lock_unlock))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setNegativeButtonText(ctx.getString(R.string.btn_cancel))
                .build()
        )
    }

    // Otomatis tawarkan sidik jari saat mode biometric
    LaunchedEffect(Unit) { if (mode == "biometric") tryBio() }

    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    Column(modifier = Modifier.fillMaxSize().background(surfaceColor), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(PhosphorIcons.Fingerprint, contentDescription = null, tint = colors.brand, modifier = Modifier.size(56.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text(stringResource(R.string.set_lock_unlock), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = textColor)
        Spacer(modifier = Modifier.height(8.dp))
        Text(stringResource(R.string.set_lock_enter_pin), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(16.dp))
        PinDots(input.length)
        if (error.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(error, color = colors.brand, style = MaterialTheme.typography.bodySmall)
        }
        LockoutNotice(lockRemainingMs)
        Spacer(modifier = Modifier.height(20.dp))
        PinPad(onDigit = { d ->
            lockRemainingMs = AppLockHelper.lockoutRemainingMs(ctx)
            if (lockRemainingMs <= 0L && input.length < 6) {
                input += d
                val knownLen = AppLockHelper.pinLength(ctx)
                if (PinCheckPolicy.shouldCheck(input.length, knownLen) && AppLockHelper.checkPin(ctx, input)) {
                    onUnlocked()
                } else if (PinCheckPolicy.shouldFailOut(input.length, knownLen)) {
                    lockRemainingMs = AppLockHelper.lockoutRemainingMs(ctx)
                    error = ctx.getString(R.string.set_lock_wrong)
                    input = ""
                }
            }
        }, onBack = { if (input.isNotEmpty()) input = input.dropLast(1) })
        if (mode == "biometric") {
            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = { tryBio() }) { Text(stringResource(R.string.set_lock_biometric), color = colors.brand, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Dialog verifikasi sekali-per-sesi sebelum ubahan sensitif di Settings (PIN + opsi sidik jari). */
@Composable
fun SettingsAuthDialog(onAuthed: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val mode = remember { AppLockHelper.getMode(ctx) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var lockRemainingMs by rememberLockRemainingMsState()

    fun tryBio() {
        val act = ctx as? FragmentActivity ?: return
        val prompt = BiometricPrompt(
            act,
            ContextCompat.getMainExecutor(ctx),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onAuthed()
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(ctx.getString(R.string.set_auth_title))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setNegativeButtonText(ctx.getString(R.string.btn_cancel))
                .build()
        )
    }

    // Otomatis tawarkan sidik jari saat mode biometric
    LaunchedEffect(Unit) { if (mode == "biometric") tryBio() }

    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        title = { Text(stringResource(R.string.set_auth_title), color = textColor, fontWeight = FontWeight.Bold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (mode == "biometric") {
                    Icon(PhosphorIcons.Fingerprint, contentDescription = null, tint = colors.brand, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Text(stringResource(R.string.set_auth_hint), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(12.dp))
                PinDots(input.length)
                if (error.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(error, color = colors.expense, style = MaterialTheme.typography.bodySmall)
                }
                LockoutNotice(lockRemainingMs)
                Spacer(modifier = Modifier.height(12.dp))
                PinPad(
                    onDigit = { d ->
                        lockRemainingMs = AppLockHelper.lockoutRemainingMs(ctx)
                        if (lockRemainingMs <= 0L && input.length < 6) {
                            input += d
                            val knownLen = AppLockHelper.pinLength(ctx)
                            val checkNow = PinCheckPolicy.shouldCheck(input.length, knownLen)
                            if (checkNow && AppLockHelper.checkPin(ctx, input)) {
                                onAuthed()
                            } else if (PinCheckPolicy.shouldFailOut(input.length, knownLen)) {
                                lockRemainingMs = AppLockHelper.lockoutRemainingMs(ctx)
                                error = ctx.getString(R.string.set_lock_wrong)
                                input = ""
                            }
                        }
                    },
                    onBack = { if (input.isNotEmpty()) input = input.dropLast(1) }
                )
                if (mode == "biometric") {
                    TextButton(onClick = { tryBio() }) { Text(stringResource(R.string.set_lock_biometric), color = colors.brand, fontWeight = FontWeight.Bold) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}

/** Baris titik indikator PIN: 6 titik, terisi sebanyak digit yang sudah diketik. */
@Composable
fun PinDots(
    inputLength: Int,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(6) { i ->
            Box(
                modifier =
                    Modifier.size(14.dp)
                        .background(if (i < inputLength) colors.brand else colors.border, CircleShape)
            )
        }
    }
}

/** State sisa jeda PIN yang menyegarkan dirinya sendiri tiap setengah detik selama terkunci. */
@Composable
fun rememberLockRemainingMsState(): MutableLongState {
    val ctx = LocalContext.current
    val state = remember { mutableLongStateOf(AppLockHelper.lockoutRemainingMs(ctx)) }
    LaunchedEffect(state.longValue) {
        if (state.longValue > 0L) {
            delay(PinLockout.TICK_MS)
            state.longValue = AppLockHelper.lockoutRemainingMs(ctx)
        }
    }
    return state
}

/** Pemberitahuan sisa jeda sesudah PIN salah berulang; kosong bila tidak terkunci. */
@Composable
private fun LockoutNotice(remainingMs: Long) {
    if (remainingMs <= 0L) return
    val colors = MaterialTheme.layzeeColors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            stringResource(R.string.set_lock_locked_out, PinLockout.remainingSecondsCeil(remainingMs)),
            color = colors.expense,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
