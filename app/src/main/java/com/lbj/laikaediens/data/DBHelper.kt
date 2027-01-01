package com.lbj.laikaediens.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.lbj.laikaediens.model.CartEntry
import com.lbj.laikaediens.model.EdnicaModel
import com.lbj.laikaediens.model.MenuItemModel
import com.lbj.laikaediens.model.OrderSummaryModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.core.database.sqlite.transaction

class LaikaEdiensDbHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE Ednicas (
                ednica_id INTEGER PRIMARY KEY AUTOINCREMENT,
                identifikators TEXT NOT NULL UNIQUE,
                nosaukums TEXT NOT NULL,
                adrese TEXT NOT NULL,
                darba_laiks TEXT NOT NULL,
                noslogojums TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE Edienkarte (
                ediens_id INTEGER PRIMARY KEY AUTOINCREMENT,
                ednica_id INTEGER NOT NULL,
                nosaukums TEXT NOT NULL,
                cena REAL NOT NULL CHECK (cena > 0),
                kategorija TEXT NOT NULL,
                FOREIGN KEY (ednica_id) REFERENCES Ednicas(ednica_id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE Pasutijumi (
                pasutijums_id INTEGER PRIMARY KEY AUTOINCREMENT,
                ednica_id INTEGER NOT NULL,
                apmeklejuma_laiks TEXT NOT NULL,
                kopsumma REAL NOT NULL CHECK (kopsumma >= 0),
                statuss TEXT NOT NULL,
                klients_ieradies INTEGER NOT NULL DEFAULT 0,
                izveides_laiks TEXT NOT NULL,
                FOREIGN KEY (ednica_id) REFERENCES Ednicas(ednica_id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE PasutitaPrece (
                pprece_id INTEGER PRIMARY KEY AUTOINCREMENT,
                pasutijums_id INTEGER NOT NULL,
                nosaukums TEXT NOT NULL,
                daudzums INTEGER NOT NULL CHECK (daudzums > 0),
                cena REAL NOT NULL CHECK (cena > 0),
                FOREIGN KEY (pasutijums_id) REFERENCES Pasutijumi(pasutijums_id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE Maksajumi (
                maksajums_id INTEGER PRIMARY KEY AUTOINCREMENT,
                pasutijums_id INTEGER NOT NULL UNIQUE,
                maksajuma_veids TEXT NOT NULL,
                summa REAL NOT NULL,
                transaktu_id TEXT NOT NULL,
                statuss TEXT NOT NULL,
                maksajuma_laiks TEXT NOT NULL,
                FOREIGN KEY (pasutijums_id) REFERENCES Pasutijumi(pasutijums_id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        seedInitialData(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS Maksajumi")
        db.execSQL("DROP TABLE IF EXISTS PasutitaPrece")
        db.execSQL("DROP TABLE IF EXISTS Pasutijumi")
        db.execSQL("DROP TABLE IF EXISTS Edienkarte")
        db.execSQL("DROP TABLE IF EXISTS Ednicas")
        onCreate(db)
    }

    private fun seedInitialData(db: SQLiteDatabase) {
        val canteens = listOf(
            listOf("EDN_LIE_01", "RTU Liepājas ēdnīca", "Lielā iela 14, Liepāja", "08:00-16:30", "Vidējs (55%)"),
            listOf("EDN_LIE_02", "Pusdienu oāze", "Graudu iela 25, Liepāja", "10:00-19:00", "Zems (20%)"),
            listOf("EDN_LIE_03", "Ātrais bistro", "Jūras iela 12, Liepāja", "09:00-15:00", "Augsts (85%)")
        )

        val canteenIds = mutableListOf<Long>()
        for (c in canteens) {
            val cv = ContentValues().apply {
                put("identifikators", c[0])
                put("nosaukums", c[1])
                put("adrese", c[2])
                put("darba_laiks", c[3])
                put("noslogojums", c[4])
            }
            canteenIds.add(db.insert("Ednicas", null, cv))
        }

        val sampleMenu = listOf(
            Triple("Kartupeļi ar brūklenēm", 8.00, "Pamatēdiens"),
            Triple("Vista ar dārzeņiem", 12.00, "Pamatēdiens"),
            Triple("Vista karija mērcē", 13.00, "Pamatēdiens"),
            Triple("Pildīta paprika", 11.00, "Pamatēdiens"),
            Triple("Ķirbju biezenis", 7.00, "Zupa"),
            Triple("Garneles krēmīgā mērcē", 14.00, "Pamatēdiens")
        )

        for (cId in canteenIds) {
            for ((name, price, cat) in sampleMenu) {
                val mv = ContentValues().apply {
                    put("ednica_id", cId)
                    put("nosaukums", name)
                    put("cena", price)
                    put("kategorija", cat)
                }
                db.insert("Edienkarte", null, mv)
            }
        }
    }

    fun getAllEdnicas(): List<EdnicaModel> {
        val list = mutableListOf<EdnicaModel>()
        readableDatabase.rawQuery(
            "SELECT ednica_id, identifikators, nosaukums, adrese, darba_laiks, noslogojums FROM Ednicas ORDER BY ednica_id",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    EdnicaModel(
                        ednicaId = cursor.getInt(0),
                        identifikators = cursor.getString(1),
                        nosaukums = cursor.getString(2),
                        adrese = cursor.getString(3),
                        darbaLaiks = cursor.getString(4),
                        noslogojums = cursor.getString(5)
                    )
                )
            }
        }
        return list
    }

    fun validateVisitTime(darbaLaiks: String, selectedTimeHhMm: String): Pair<Boolean, String> {
        val timeRegex = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")
        if (!timeRegex.matches(selectedTimeHhMm.trim())) {
            return false to "Nederīgs laika formāts! Ievadiet laiku formātā HH:MM (piem., 12:30)."
        }

        val parts = darbaLaiks.split("-")
        if (parts.size != 2 || !timeRegex.matches(parts[0].trim()) || !timeRegex.matches(parts[1].trim())) {
            return false to "Ēdnīcas darba laika dati nav korekti."
        }

        val selectedMinutes = toMinutes(selectedTimeHhMm.trim())
        val startMinutes = toMinutes(parts[0].trim())
        val endMinutes = toMinutes(parts[1].trim())

        return if (selectedMinutes in startMinutes..endMinutes) {
            true to "Laiks ${selectedTimeHhMm.trim()} ir derīgs (ēdnīcas darba laiks: $darbaLaiks)."
        } else {
            false to "Izvēlētais laiks (${selectedTimeHhMm.trim()}) ir ārpus ēdnīcas darba laika ($darbaLaiks)!"
        }
    }

    private fun toMinutes(hhMm: String): Int {
        val (h, m) = hhMm.split(":").map { it.toInt() }
        return h * 60 + m
    }

    fun getMenuForEdnica(ednicaId: Int): List<MenuItemModel> {
        val list = mutableListOf<MenuItemModel>()
        readableDatabase.rawQuery(
            "SELECT ediens_id, ednica_id, nosaukums, cena, kategorija FROM Edienkarte WHERE ednica_id = ? ORDER BY ediens_id",
            arrayOf(ednicaId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    MenuItemModel(
                        id = cursor.getInt(0),
                        ednicaId = cursor.getInt(1),
                        nosaukums = cursor.getString(2),
                        cena = cursor.getDouble(3),
                        kategorija = cursor.getString(4)
                    )
                )
            }
        }
        return list
    }

    fun createOrder(
        ednicaId: Int,
        apmeklejumaLaiks: String,
        cartItems: List<CartEntry>
    ): Long {
        if (cartItems.isEmpty()) return -1L

        val total = cartItems.sumOf { it.starpsumma }
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val db = writableDatabase

        var orderId = -1L
        db.transaction {
            try {
                val orderValues = ContentValues().apply {
                    put("ednica_id", ednicaId)
                    put("apmeklejuma_laiks", apmeklejumaLaiks)
                    put("kopsumma", total)
                    put("statuss", "GAIDA_APMAKSU")
                    put("klients_ieradies", 0)
                    put("izveides_laiks", now)
                }
                orderId = insertOrThrow("Pasutijumi", null, orderValues)

                for ((menuItem, daudzums) in cartItems) {
                    val itemValues = ContentValues().apply {
                        put("pasutijums_id", orderId)
                        put("nosaukums", menuItem.nosaukums)
                        put("daudzums", daudzums)
                        put("cena", menuItem.cena)
                    }
                    insertOrThrow("PasutitaPrece", null, itemValues)
                }

            } finally {
            }
        }
        return orderId
    }

    fun processPayment(
        pasutijumsId: Int,
        paymentMethod: String,
        isApproved: Boolean
    ): String {
        val db = writableDatabase
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

        if (!isApproved) {
            // Saskaņā ar P5: atteices/atcelšanas gadījumā pasūtījums tiek dzēsts
            val deleted = db.delete(
                "Pasutijumi",
                "pasutijums_id = ?",
                arrayOf(pasutijumsId.toString())
            )
            return if (deleted > 0) {
                "Maksājums noraidīts/atcelts. Pasūtījums #$pasutijumsId dzēsts no DB."
            } else {
                "Pasūtījums #$pasutijumsId nav atrasts."
            }
        }

        var amount = 0.0
        db.rawQuery(
            "SELECT kopsumma FROM Pasutijumi WHERE pasutijums_id = ?",
            arrayOf(pasutijumsId.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                amount = cursor.getDouble(0)
            } else {
                return "Pasūtījums #$pasutijumsId nav atrasts."
            }
        }

        val txId = "TX-${System.currentTimeMillis()}"
        db.transaction {
            try {
                val payValues = ContentValues().apply {
                    put("pasutijums_id", pasutijumsId)
                    put("maksajuma_veids", paymentMethod)
                    put("summa", amount)
                    put("transaktu_id", txId)
                    put("statuss", "APSTIPRINATS")
                    put("maksajuma_laiks", now)
                }
                insertWithOnConflict("Maksajumi", null, payValues, SQLiteDatabase.CONFLICT_REPLACE)

                val orderValues = ContentValues().apply {
                    put("statuss", "APMAKSATS")
                }
                update(
                    "Pasutijumi",
                    orderValues,
                    "pasutijums_id = ?",
                    arrayOf(pasutijumsId.toString())
                )

            } finally {
            }
        }

        return "Maksājums apstiprināts ($txId). Pasūtījums #$pasutijumsId nodots ēdnīcas rindā."
    }

    fun updateOrderStatus(pasutijumsId: Int, newStatus: String): Boolean {
        val values = ContentValues().apply {
            put("statuss", newStatus)
        }
        return writableDatabase.update(
            "Pasutijumi",
            values,
            "pasutijums_id = ?",
            arrayOf(pasutijumsId.toString())
        ) > 0
    }

    fun markClientArrived(pasutijumsId: Int): Boolean {
        val values = ContentValues().apply {
            put("klients_ieradies", 1)
        }
        return writableDatabase.update(
            "Pasutijumi",
            values,
            "pasutijums_id = ?",
            arrayOf(pasutijumsId.toString())
        ) > 0
    }

    fun getAllOrdersWithDetails(): List<OrderSummaryModel> {
        val result = mutableListOf<OrderSummaryModel>()
        val query = """
            SELECT p.pasutijums_id, e.nosaukums, p.apmeklejuma_laiks, p.kopsumma,
                   p.statuss, p.klients_ieradies, p.izveides_laiks
            FROM Pasutijumi p
            JOIN Ednicas e ON p.ednica_id = e.ednica_id
            ORDER BY p.pasutijums_id DESC
        """.trimIndent()

        readableDatabase.rawQuery(query, null).use { cursor ->
            while (cursor.moveToNext()) {
                val orderId = cursor.getInt(0)
                val itemsText = getOrderItemsSummary(orderId)
                result.add(
                    OrderSummaryModel(
                        pasutijumsId = orderId,
                        ednicaNosaukums = cursor.getString(1),
                        apmeklejumaLaiks = cursor.getString(2),
                        kopsumma = cursor.getDouble(3),
                        statuss = cursor.getString(4),
                        klientsIeradies = cursor.getInt(5) == 1,
                        izveidesLaiks = cursor.getString(6),
                        precesTeksts = itemsText
                    )
                )
            }
        }
        return result
    }

    private fun getOrderItemsSummary(pasutijumsId: Int): String {
        val parts = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT nosaukums, daudzums, cena FROM PasutitaPrece WHERE pasutijums_id = ?",
            arrayOf(pasutijumsId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0)
                val qty = cursor.getInt(1)
                val price = cursor.getDouble(2)
                parts.add("$name x$qty (${String.format(Locale.US, "%.2f", price * qty)} €)")
            }
        }
        return if (parts.isEmpty()) "Nav preču" else parts.joinToString(", ")
    }

    fun insertEdnica(
        nosaukums: String,
        adrese: String,
        darbaLaiks: String,
        noslogojums: String = "Zems (15%)"
    ): Pair<Boolean, String> {
        val cleanName = nosaukums.trim()
        val cleanAddr = adrese.trim()
        val cleanHours = darbaLaiks.trim()

        if (cleanName.isEmpty() || cleanAddr.isEmpty() || cleanHours.isEmpty()) {
            return false to "Aizpildiet nosaukumu, adresi un darba laiku!"
        }
        if (cleanName.length > 30) {
            return false to "Ēdnīcas nosaukums nedrīkst pārsniegt 30 simbolus!"
        }

        val baseId = cleanName
            .uppercase(Locale.getDefault())
            .replace(Regex("[^A-Z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "EDN" }
            .take(20)

        var candidateId = baseId
        var suffix = 1
        while (existsIdentifikators(candidateId)) {
            candidateId = "${baseId}_$suffix"
            suffix++
        }

        val db = writableDatabase
        var insertedId = -1L
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("identifikators", candidateId)
                put("nosaukums", cleanName)
                put("adrese", cleanAddr)
                put("darba_laiks", cleanHours)
                put("noslogojums", noslogojums)
            }
            insertedId = db.insertOrThrow("Ednicas", null, cv)

            val defaultMenu = listOf(
                Triple("Kartupeļi ar brūklenēm", 8.00, "Pamatēdiens"),
                Triple("Vista ar dārzeņiem", 12.00, "Pamatēdiens"),
                Triple("Ķirbju biezenis", 7.00, "Zupa")
            )
            for ((itemName, price, category) in defaultMenu) {
                val mv = ContentValues().apply {
                    put("ednica_id", insertedId)
                    put("nosaukums", itemName)
                    put("cena", price)
                    put("kategorija", category)
                }
                db.insertOrThrow("Edienkarte", null, mv)
            }
            db.setTransactionSuccessful()
        } catch (e: Exception) {
            return false to "Neizdevās saglabāt ēdnīcu: ${e.message}"
        } finally {
            db.endTransaction()
        }

        return true to "Ēdnīca \"$cleanName\" pievienota ($cleanHours)."
    }

    fun updateEdnicaDetails(
        ednicaId: Int,
        nosaukums: String,
        adrese: String,
        darbaLaiks: String
    ): Pair<Boolean, String> {
        val cleanName = nosaukums.trim()
        val cleanAddr = adrese.trim()
        val cleanHours = darbaLaiks.trim()

        if (cleanName.isEmpty() || cleanAddr.isEmpty() || cleanHours.isEmpty()) {
            return false to "Visiem laukiem jābūt aizpildītiem!"
        }
        if (cleanName.length > 30) {
            return false to "Nosaukums nevar būt garāks par 30 simboliem!"
        }

        val cv = ContentValues().apply {
            put("nosaukums", cleanName)
            put("adrese", cleanAddr)
            put("darba_laiks", cleanHours)
        }
        val rows = writableDatabase.update(
            "Ednicas",
            cv,
            "ednica_id = ?",
            arrayOf(ednicaId.toString())
        )
        return if (rows > 0) {
            true to "Ēdnīcas dati atjaunināti ($cleanHours)."
        } else {
            false to "Ēdnīca nav atrasta."
        }
    }

    fun deleteEdnicaById(ednicaId: Int): Pair<Boolean, String> {
        val rows = writableDatabase.delete(
            "Ednicas",
            "ednica_id = ?",
            arrayOf(ednicaId.toString())
        )
        return if (rows > 0) {
            true to "Ēdnīca dzēsta no datubāzes."
        } else {
            false to "Ēdnīcu neizdevās dzēst."
        }
    }

    private fun existsIdentifikators(identifikators: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM Ednicas WHERE identifikators = ? LIMIT 1",
            arrayOf(identifikators)
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    companion object {
        private const val DATABASE_NAME = "laika_ediens.db"
        private const val DATABASE_VERSION = 1
    }
}