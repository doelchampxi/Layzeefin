package com.layzee.finance

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.layzee.finance.ui.icons.PhosphorIcons

/**
 * Ikon modern (line-style konsisten) untuk tiap kategori.
 * Prioritas: iconKey pilihan user -> pemetaan nama otomatis (kategori lama tetap aman).
 */
fun iconForCategory(name: String, iconKey: String? = null): ImageVector {
    if (!iconKey.isNullOrBlank()) return iconForKey(iconKey)
    val n = name.lowercase()
    return when {
        "makan" in n || "dapur" in n || "kuliner" in n || "jajan" in n -> PhosphorIcons.Restaurant
        "transport" in n || "bensin" in n || "parkir" in n || "ojek" in n || "tol" in n -> PhosphorIcons.DirectionsCar
        "belanja" in n || "shopping" in n -> PhosphorIcons.ShoppingBag
        "tagihan" in n || "listrik" in n || "air" in n || "internet" in n || "iuran" in n -> PhosphorIcons.Receipt
        "sehat" in n || "kesehatan" in n || "obat" in n || "dokter" in n -> PhosphorIcons.Favorite
        "hiburan" in n || "nonton" in n || "game" in n || "liburan" in n -> PhosphorIcons.SportsEsports
        "pendidikan" in n || "sekolah" in n || "kursus" in n || "buku" in n -> PhosphorIcons.School
        "gaji" in n || "pendapatan" in n || "bonus" in n || "pemasukan" in n -> PhosphorIcons.AttachMoney
        "tabungan" in n || "nabung" in n -> PhosphorIcons.Savings
        "hutang" in n || "utang" in n || "piutang" in n || "paylater" in n -> PhosphorIcons.CreditCard
        "donasi" in n || "sedekah" in n || "amal" in n -> PhosphorIcons.VolunteerActivism
        "rumah" in n || "kontrakan" in n || "kos" in n -> PhosphorIcons.Home
        else -> PhosphorIcons.Label
    }
}

/**
 * Ikon dari key pilihan user. Key = nama snake_case ikon Material
 * (mis. "restaurant", "directions_car"). Key tak dikenal -> ikon Label.
 */
fun iconForKey(key: String): ImageVector = when (key) {
    "restaurant" -> PhosphorIcons.Restaurant
    "fastfood" -> PhosphorIcons.Fastfood
    "local_cafe" -> PhosphorIcons.LocalCafe
    "cake" -> PhosphorIcons.Cake
    "directions_car" -> PhosphorIcons.DirectionsCar
    "directions_bus" -> PhosphorIcons.DirectionsBus
    "train" -> PhosphorIcons.Train
    "flight" -> PhosphorIcons.Flight
    "local_gas_station" -> PhosphorIcons.LocalGasStation
    "two_wheeler" -> PhosphorIcons.TwoWheeler
    "shopping_bag" -> PhosphorIcons.ShoppingBag
    "shopping_cart" -> PhosphorIcons.ShoppingCart
    "store" -> PhosphorIcons.Store
    "receipt" -> PhosphorIcons.Receipt
    "receipt_long" -> PhosphorIcons.ReceiptLong
    "favorite" -> PhosphorIcons.Favorite
    "medical_services" -> PhosphorIcons.MedicalServices
    "fitness_center" -> PhosphorIcons.FitnessCenter
    "spa" -> PhosphorIcons.Spa
    "sports_esports" -> PhosphorIcons.SportsEsports
    "sports_soccer" -> PhosphorIcons.SportsSoccer
    "movie" -> PhosphorIcons.Movie
    "music_note" -> PhosphorIcons.MusicNote
    "celebration" -> PhosphorIcons.Celebration
    "school" -> PhosphorIcons.School
    "menu_book" -> PhosphorIcons.MenuBook
    "work" -> PhosphorIcons.Work
    "laptop" -> PhosphorIcons.Laptop
    "phone_android" -> PhosphorIcons.PhoneAndroid
    "wifi" -> PhosphorIcons.Wifi
    "attach_money" -> PhosphorIcons.AttachMoney
    "savings" -> PhosphorIcons.Savings
    "credit_card" -> PhosphorIcons.CreditCard
    "account_balance" -> PhosphorIcons.AccountBalance
    "payments" -> PhosphorIcons.Payments
    "wallet" -> PhosphorIcons.Wallet
    "trending_up" -> PhosphorIcons.TrendingUp
    "pie_chart" -> PhosphorIcons.PieChart
    "home" -> PhosphorIcons.Home
    "apartment" -> PhosphorIcons.Apartment
    "pets" -> PhosphorIcons.Pets
    "child_care" -> PhosphorIcons.ChildCare
    "bolt" -> PhosphorIcons.Bolt
    "water_drop" -> PhosphorIcons.WaterDrop
    "lightbulb" -> PhosphorIcons.Lightbulb
    "volunteer_activism" -> PhosphorIcons.VolunteerActivism
    "card_giftcard" -> PhosphorIcons.CardGiftcard
    "beach_access" -> PhosphorIcons.BeachAccess
    "park" -> PhosphorIcons.Park
    else -> PhosphorIcons.Label
}

/** Daftar ikon untuk pemilih ikon kategori di UI: (key, ikon), urut alfabetis key. */
val availableCategoryIcons: List<Pair<String, ImageVector>> = listOf(
    "account_balance" to PhosphorIcons.AccountBalance,
    "apartment" to PhosphorIcons.Apartment,
    "attach_money" to PhosphorIcons.AttachMoney,
    "beach_access" to PhosphorIcons.BeachAccess,
    "bolt" to PhosphorIcons.Bolt,
    "cake" to PhosphorIcons.Cake,
    "card_giftcard" to PhosphorIcons.CardGiftcard,
    "celebration" to PhosphorIcons.Celebration,
    "child_care" to PhosphorIcons.ChildCare,
    "credit_card" to PhosphorIcons.CreditCard,
    "directions_bus" to PhosphorIcons.DirectionsBus,
    "directions_car" to PhosphorIcons.DirectionsCar,
    "fastfood" to PhosphorIcons.Fastfood,
    "favorite" to PhosphorIcons.Favorite,
    "fitness_center" to PhosphorIcons.FitnessCenter,
    "flight" to PhosphorIcons.Flight,
    "home" to PhosphorIcons.Home,
    "laptop" to PhosphorIcons.Laptop,
    "lightbulb" to PhosphorIcons.Lightbulb,
    "local_cafe" to PhosphorIcons.LocalCafe,
    "local_gas_station" to PhosphorIcons.LocalGasStation,
    "medical_services" to PhosphorIcons.MedicalServices,
    "menu_book" to PhosphorIcons.MenuBook,
    "movie" to PhosphorIcons.Movie,
    "music_note" to PhosphorIcons.MusicNote,
    "park" to PhosphorIcons.Park,
    "payments" to PhosphorIcons.Payments,
    "pets" to PhosphorIcons.Pets,
    "phone_android" to PhosphorIcons.PhoneAndroid,
    "pie_chart" to PhosphorIcons.PieChart,
    "receipt" to PhosphorIcons.Receipt,
    "receipt_long" to PhosphorIcons.ReceiptLong,
    "restaurant" to PhosphorIcons.Restaurant,
    "savings" to PhosphorIcons.Savings,
    "school" to PhosphorIcons.School,
    "shopping_bag" to PhosphorIcons.ShoppingBag,
    "shopping_cart" to PhosphorIcons.ShoppingCart,
    "spa" to PhosphorIcons.Spa,
    "sports_esports" to PhosphorIcons.SportsEsports,
    "sports_soccer" to PhosphorIcons.SportsSoccer,
    "store" to PhosphorIcons.Store,
    "train" to PhosphorIcons.Train,
    "trending_up" to PhosphorIcons.TrendingUp,
    "two_wheeler" to PhosphorIcons.TwoWheeler,
    "volunteer_activism" to PhosphorIcons.VolunteerActivism,
    "wallet" to PhosphorIcons.Wallet,
    "water_drop" to PhosphorIcons.WaterDrop,
    "wifi" to PhosphorIcons.Wifi,
    "work" to PhosphorIcons.Work
)

/** Ikon bottom navigation yang modern & bermakna. */
object NavIcons {
    val Record: ImageVector = PhosphorIcons.AccountBalanceWallet
    val Savings: ImageVector = PhosphorIcons.Savings
    val Debt: ImageVector = PhosphorIcons.SwapHoriz
    val Report: ImageVector = PhosphorIcons.PieChart
    val Settings: ImageVector = PhosphorIcons.Settings
}
