package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import org.junit.Rule
import org.junit.Test

/**
 * Screenshot: komponen ASLI HomeScreen yang bisa dirender terisolasi
 * (AccountPickerRow). CalculatorDialog memakai AlertDialog (jendela terpisah)
 * sehingga tidak tertangkap Paparazzi; pad kalkulator dapat baselinenya
 * sebagai komponen AmountPad.
 */
class HomeWidgetsScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private val accounts =
        listOf(
            Account(id = "1", name = "Cash", balance = 1_500_000L),
            Account(id = "2", name = "BCA", balance = 12_480_000L)
        )

    @Test
    fun accountPicker_light() {
        paparazzi.snapshot {
            LayzeeFinanceTheme(darkTheme = false) {
                Column(Modifier.background(MaterialTheme.colorScheme.background).padding(20.dp)) {
                    AccountPickerRow(
                        label = "Akun",
                        accounts = accounts,
                        selectedId = "2",
                        onSelect = {}
                    )
                }
            }
        }
    }

    @Test
    fun accountPicker_dark() {
        paparazzi.snapshot {
            LayzeeFinanceTheme(darkTheme = true) {
                Column(Modifier.background(MaterialTheme.colorScheme.background).padding(20.dp)) {
                    AccountPickerRow(
                        label = "Akun",
                        accounts = accounts,
                        selectedId = "2",
                        onSelect = {}
                    )
                }
            }
        }
    }
}
