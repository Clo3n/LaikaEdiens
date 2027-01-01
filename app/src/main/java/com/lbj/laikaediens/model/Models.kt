package com.lbj.laikaediens.model

data class EdnicaModel(
    val ednicaId: Int,
    val identifikators: String,
    val nosaukums: String,
    val adrese: String,
    val darbaLaiks: String,
    val noslogojums: String
)

data class MenuItemModel(
    val id: Int,
    val ednicaId: Int,
    val nosaukums: String,
    val cena: Double,
    val kategorija: String
)

data class CartEntry(
    val menuItem: MenuItemModel,
    var daudzums: Int
) {
    val starpsumma: Double
        get() = menuItem.cena * daudzums
}

data class OrderSummaryModel(
    val pasutijumsId: Int,
    val ednicaNosaukums: String,
    val apmeklejumaLaiks: String,
    val kopsumma: Double,
    val statuss: String,
    val klientsIeradies: Boolean,
    val izveidesLaiks: String,
    val precesTeksts: String
)