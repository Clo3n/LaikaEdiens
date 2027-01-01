package com.lbj.laikaediens

import androidx.annotation.DrawableRes
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.graphics.toColorInt
import com.lbj.laikaediens.data.LaikaEdiensDbHelper
import com.lbj.laikaediens.model.CartEntry
import com.lbj.laikaediens.model.EdnicaModel
import com.lbj.laikaediens.model.MenuItemModel
import com.lbj.laikaediens.model.OrderSummaryModel
import java.util.Locale

class MainActivity : ComponentActivity() {

    private enum class UserRole {
        REGULAR_USER,
        RESTAURANT_WORKER,
        SYSTEM_ADMIN
    }

    private lateinit var dbHelper: LaikaEdiensDbHelper

    private var currentRole: UserRole = UserRole.REGULAR_USER
    private var ednicas: List<EdnicaModel> = emptyList()
    private var selectedEdnica: EdnicaModel? = null
    private var timeVerifiedForCurrentEdnica = false
    private var verifiedVisitTime: String = "12:15"

    private var menuItems: List<MenuItemModel> = emptyList()
    private val cart = mutableMapOf<Int, CartEntry>()

    private var orders: List<OrderSummaryModel> = emptyList()
    private var selectedOrderId: Int? = null

    private lateinit var btnRoleUser: Button
    private lateinit var btnRoleWorker: Button
    private lateinit var btnRoleAdmin: Button

    private lateinit var userRoleUi: LinearLayout
    private lateinit var workerRoleUi: LinearLayout
    private lateinit var adminRoleUi: LinearLayout

    private lateinit var userSubSec1: LinearLayout
    private lateinit var userSubSec2: LinearLayout
    private lateinit var userSubSec3: LinearLayout
    private lateinit var spUserEdnica: Spinner
    private lateinit var npHours: NumberPicker
    private lateinit var npQuarterHours: NumberPicker
    private lateinit var tvEdnicaInfo: TextView
    private lateinit var tvPrepWindowPreview: TextView
    private lateinit var tvTimeValidationStatus: TextView
    private lateinit var llMenuList: LinearLayout
    private lateinit var tvCartSummary: TextView
    private lateinit var tvUserOrderStatus: TextView
    private lateinit var tvUserOrdersList: TextView
    private lateinit var tvWorkerSelectedBanner: TextView
    private lateinit var tvWorkerQueueList: TextView
    private lateinit var spAdminEdnica: Spinner
    private lateinit var etAdminEditName: EditText
    private lateinit var etAdminEditAddress: EditText
    private lateinit var etAdminEditHours: EditText
    private lateinit var tvAdminStatus: TextView
    private lateinit var etNewEdnicaName: EditText
    private lateinit var etNewEdnicaAddress: EditText
    private lateinit var etNewEdnicaHours: EditText
    private var isGalleryView: Boolean = false
    private lateinit var btnToggleMenuView: Button
    private lateinit var llActiveOrderCard: LinearLayout
    private lateinit var llWorkerQueueCards: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dbHelper = LaikaEdiensDbHelper(this)

        setContentView(buildRootLayout())
        reloadEdnicasAndSync(keepSelectedId = null)
        refreshCartSummary()
        refreshOrdersViews()
        switchRole(UserRole.REGULAR_USER)
    }

    private fun buildRootLayout(): View {
        val scrollView = ScrollView(this).apply {
            setBackgroundColor("#F3F4F6".toColorInt())
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 36, 32, 64)
        }

        val headerCard = createCard("#FFFFFF", "#E5E7EB")
        headerCard.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 28f
            typeface = createFunTitleTypeface()
            setTextColor("#1D4ED8".toColorInt())
            letterSpacing = 0.02f
        })
        root.addView(headerCard)

        root.addView(spacer(14))

        val roleCard = createCard("#FFFFFF", "#E5E7EB", pad = 14)
        roleCard.addView(TextView(this).apply {
            text = getString(R.string.role_switcher_label)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#4B5563".toColorInt())
            setPadding(0, 0, 0, 8)
        })

        val roleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnRoleUser = createTabButton(getString(R.string.role_user)) { switchRole(UserRole.REGULAR_USER) }
        btnRoleWorker = createTabButton(getString(R.string.role_worker)) { switchRole(UserRole.RESTAURANT_WORKER) }
        btnRoleAdmin = createTabButton(getString(R.string.role_admin)) { switchRole(UserRole.SYSTEM_ADMIN) }

        roleRow.addView(btnRoleUser, weightParams(1f, endMargin = 6))
        roleRow.addView(btnRoleWorker, weightParams(1f, startMargin = 3, endMargin = 3))
        roleRow.addView(btnRoleAdmin, weightParams(1f, startMargin = 6))
        roleCard.addView(roleRow)
        root.addView(roleCard)

        root.addView(spacer(16))

        userRoleUi = buildRegularUserUi()
        workerRoleUi = buildRestaurantWorkerUi()
        adminRoleUi = buildSystemAdminUi()

        root.addView(userRoleUi)
        root.addView(workerRoleUi)
        root.addView(adminRoleUi)

        scrollView.addView(root)
        return scrollView
    }

    private fun createFunTitleTypeface(): Typeface {
        return Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
    }

    private fun switchRole(role: UserRole) {
        currentRole = role
        userRoleUi.visibility = if (role == UserRole.REGULAR_USER) View.VISIBLE else View.GONE
        workerRoleUi.visibility = if (role == UserRole.RESTAURANT_WORKER) View.VISIBLE else View.GONE
        adminRoleUi.visibility = if (role == UserRole.SYSTEM_ADMIN) View.VISIBLE else View.GONE

        styleTab(btnRoleUser, active = role == UserRole.REGULAR_USER)
        styleTab(btnRoleWorker, active = role == UserRole.RESTAURANT_WORKER)
        styleTab(btnRoleAdmin, active = role == UserRole.SYSTEM_ADMIN)

        when (role) {
            UserRole.REGULAR_USER -> {
                reloadEdnicasAndSync(keepSelectedId = selectedEdnica?.ednicaId)
                refreshOrdersViews()
            }
            UserRole.RESTAURANT_WORKER -> refreshOrdersViews()
            UserRole.SYSTEM_ADMIN -> reloadEdnicasAndSync(keepSelectedId = selectedEdnica?.ednicaId)
        }
    }

    private fun reloadEdnicasAndSync(keepSelectedId: Int?) {
        ednicas = dbHelper.getAllEdnicas()
        val namesOnly = ednicas.map { it.nosaukums }

        val userAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, namesOnly)
        spUserEdnica.adapter = userAdapter

        val adminAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, namesOnly)
        spAdminEdnica.adapter = adminAdapter

        if (ednicas.isEmpty()) {
            selectedEdnica = null
            menuItems = emptyList()
            tvEdnicaInfo.text = getString(R.string.no_canteens_available)
            llMenuList.removeAllViews()
            return
        }

        val targetIndex = ednicas.indexOfFirst { it.ednicaId == keepSelectedId }.takeIf { it >= 0 } ?: 0
        spUserEdnica.setSelection(targetIndex, false)
        spAdminEdnica.setSelection(targetIndex, false)

        selectedEdnica = ednicas[targetIndex]
        menuItems = dbHelper.getMenuForEdnica(selectedEdnica!!.ednicaId)
        refreshEdnicaDetails()
        renderMenuItems()
        populateAdminEditFields(selectedEdnica!!)
    }

    private fun buildRegularUserUi(): LinearLayout {
        val wrapper = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val subNav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnStep1 = createSecondaryButton(getString(R.string.user_step_time)) { showUserSubSection(1) }
        val btnStep2 = createSecondaryButton(getString(R.string.user_step_menu)) { showUserSubSection(2) }
        val btnStep3 = createSecondaryButton(getString(R.string.user_step_orders)) {
            refreshOrdersViews()
            showUserSubSection(3)
        }
        subNav.addView(btnStep1, weightParams(1f, endMargin = 6))
        subNav.addView(btnStep2, weightParams(1f, startMargin = 3, endMargin = 3))
        subNav.addView(btnStep3, weightParams(1f, startMargin = 6))
        wrapper.addView(subNav)

        wrapper.addView(spacer(14))

        userSubSec1 = buildUserTimeAndCanteenCard()
        userSubSec2 = buildUserMenuCard()
        userSubSec3 = buildUserOrdersCard()

        wrapper.addView(userSubSec1)
        wrapper.addView(userSubSec2)
        wrapper.addView(userSubSec3)

        showUserSubSection(1)
        return wrapper
    }

    private fun showUserSubSection(step: Int) {
        userSubSec1.visibility = if (step == 1) View.VISIBLE else View.GONE
        userSubSec2.visibility = if (step == 2) View.VISIBLE else View.GONE
        userSubSec3.visibility = if (step == 3) View.VISIBLE else View.GONE
    }

    private fun buildUserTimeAndCanteenCard(): LinearLayout {
        val wrapper = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val canteenCard = createCard("#FFFFFF", "#E5E7EB")

        val canteenHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        canteenHeader.addView(TextView(this).apply {
            text = getString(R.string.canteen_card_title)
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        }, weightParams(1f, endMargin = 8))
        canteenHeader.addView(createBadge(getString(R.string.badge_canteen), "#DBEAFE", "#1E40AF"))
        canteenCard.addView(canteenHeader)

        canteenCard.addView(spacer(12))

        val spinnerBox = createCard("#F8FAFC", "#CBD5E1", pad = 10)
        spUserEdnica = Spinner(this)
        spUserEdnica.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position in ednicas.indices) {
                    selectedEdnica = ednicas[position]
                    timeVerifiedForCurrentEdnica = false
                    cart.clear()
                    menuItems = dbHelper.getMenuForEdnica(selectedEdnica!!.ednicaId)
                    refreshEdnicaDetails()
                    renderMenuItems()
                    refreshCartSummary()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        spinnerBox.addView(spUserEdnica)
        canteenCard.addView(spinnerBox)

        canteenCard.addView(spacer(12))

        val infoBox = createCard("#F9FAFB", "#E5E7EB", pad = 12)
        tvEdnicaInfo = TextView(this).apply {
            textSize = 14f
            setTextColor("#374151".toColorInt())
            setLineSpacing(5f, 1f)
        }
        infoBox.addView(tvEdnicaInfo)
        canteenCard.addView(infoBox)

        wrapper.addView(canteenCard)
        wrapper.addView(spacer(14))

        val rollerCard = createCard("#FFFFFF", "#E5E7EB")

        val rollerHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        rollerHeader.addView(TextView(this).apply {
            text = getString(R.string.roller_time_title)
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        }, weightParams(1f, endMargin = 8))
        rollerHeader.addView(createBadge(getString(R.string.badge_roller), "#EEF2FF", "#3730A3"))
        rollerCard.addView(rollerHeader)

        rollerCard.addView(spacer(12))

        val rollerInner = createCard("#EEF2FF", "#C7D2FE", pad = 14)
        val pickersRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 8)
        }

        npHours = NumberPicker(this).apply {
            minValue = 0
            maxValue = 23
            value = 12
            wrapSelectorWheel = true
            setFormatter { String.format(Locale.US, "%02d h", it) }
            setOnValueChangedListener { _, _, _ ->
                timeVerifiedForCurrentEdnica = false
                refreshRollerPreview()
            }
        }

        val quarterLabels = arrayOf("00 min", "15 min", "30 min", "45 min")
        npQuarterHours = NumberPicker(this).apply {
            minValue = 0
            maxValue = quarterLabels.lastIndex
            displayedValues = quarterLabels
            value = 1
            wrapSelectorWheel = true
            setOnValueChangedListener { _, _, _ ->
                timeVerifiedForCurrentEdnica = false
                refreshRollerPreview()
            }
        }

        pickersRow.addView(npHours, weightParams(1f, endMargin = 16))
        pickersRow.addView(npQuarterHours, weightParams(1f, startMargin = 16))
        rollerInner.addView(pickersRow)

        tvPrepWindowPreview = TextView(this).apply {
            textSize = 13f
            setTextColor("#1F2937".toColorInt())
            setLineSpacing(4f, 1f)
        }
        rollerInner.addView(tvPrepWindowPreview)
        rollerCard.addView(rollerInner)

        rollerCard.addView(spacer(14))

        val btnCheck = createPrimaryButton(getString(R.string.check_time_btn)) {
            val ednica = selectedEdnica ?: return@createPrimaryButton
            val chosenHhMm = getRollerTimeHhMm()
            val (isValid, message) = dbHelper.validateVisitTime(ednica.darbaLaiks, chosenHhMm)
            tvTimeValidationStatus.text = message

            if (isValid) {
                timeVerifiedForCurrentEdnica = true
                verifiedVisitTime = chosenHhMm
                tvTimeValidationStatus.setTextColor("#065F46".toColorInt())
                showUserSubSection(2)
            } else {
                timeVerifiedForCurrentEdnica = false
                tvTimeValidationStatus.setTextColor("#991B1B".toColorInt())
            }
        }
        rollerCard.addView(btnCheck)

        tvTimeValidationStatus = TextView(this).apply {
            text = getString(R.string.time_not_checked)
            textSize = 14f
            setTextColor("#4B5563".toColorInt())
            setPadding(0, 12, 0, 0)
        }
        rollerCard.addView(tvTimeValidationStatus)

        wrapper.addView(rollerCard)
        return wrapper
    }

    private fun getRollerTimeHhMm(): String {
        val h = npHours.value
        val m = npQuarterHours.value * 15
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun refreshRollerPreview() {
        val visitMin = npHours.value * 60 + npQuarterHours.value * 15
        val day = 24 * 60
        val prepStart = ((visitMin - 15) % day + day) % day
        val completeEnd = (visitMin + 15) % day
        tvPrepWindowPreview.text = getString(
            R.string.prep_window_preview,
            formatMinutes(prepStart),
            formatMinutes(visitMin),
            formatMinutes(completeEnd)
        )
    }

    private fun refreshEdnicaDetails() {
        val e = selectedEdnica ?: return
        tvEdnicaInfo.text = getString(
            R.string.ednica_details_fmt,
            e.adrese,
            e.darbaLaiks,
            e.noslogojums
        )
        refreshRollerPreview()
    }

    private fun buildUserMenuCard(): LinearLayout {
        val card = createCard("#FFFFFF", "#E5E7EB")

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        headerRow.addView(TextView(this).apply {
            text = getString(R.string.user_section2_title)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        }, weightParams(1f, endMargin = 8))

        btnToggleMenuView = createSecondaryButton(getString(R.string.menu_gallery_btn)) {
            isGalleryView = !isGalleryView
            btnToggleMenuView.text = if (isGalleryView) {
                getString(R.string.menu_list_btn)
            } else {
                getString(R.string.menu_gallery_btn)
            }
            renderMenuItems()
        }
        headerRow.addView(btnToggleMenuView)
        card.addView(headerRow)

        llMenuList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 12)
        }
        card.addView(llMenuList)

        val summaryBox = createCard("#F9FAFB", "#E5E7EB", pad = 14)
        tvCartSummary = TextView(this).apply {
            textSize = 14f
            setTextColor("#111827".toColorInt())
            setLineSpacing(5f, 1f)
        }
        summaryBox.addView(tvCartSummary)
        card.addView(summaryBox)

        card.addView(spacer(14))

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnClear = createSecondaryButton(getString(R.string.clear_cart_btn)) {
            cart.clear()
            refreshCartSummary()
        }
        val btnSubmit = createPrimaryButton(getString(R.string.submit_order_btn)) {
            val ednica = selectedEdnica ?: return@createPrimaryButton
            if (!timeVerifiedForCurrentEdnica) {
                Toast.makeText(this@MainActivity, getString(R.string.toast_verify_time_first), Toast.LENGTH_LONG).show()
                showUserSubSection(1)
                return@createPrimaryButton
            }
            if (cart.isEmpty()) {
                Toast.makeText(this@MainActivity, getString(R.string.toast_empty_cart), Toast.LENGTH_SHORT).show()
                return@createPrimaryButton
            }

            val createdId = dbHelper.createOrder(ednica.ednicaId, verifiedVisitTime, cart.values.toList())
            if (createdId > 0) {
                selectedOrderId = createdId.toInt()
                cart.clear()
                refreshCartSummary()
                refreshOrdersViews()

                val period = computeTimePeriod(verifiedVisitTime)
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.toast_order_created, createdId.toInt(), period.startPrep, period.endComplete),
                    Toast.LENGTH_LONG
                ).show()
                showUserSubSection(3)
            }
        }

        btnRow.addView(btnClear, weightParams(1f, endMargin = 8))
        btnRow.addView(btnSubmit, weightParams(1f, startMargin = 8))
        card.addView(btnRow)

        return card
    }

    private fun renderMenuItems() {
        llMenuList.removeAllViews()
        if (!isGalleryView) {
            for (item in menuItems) {
                val rowCard = createCard("#F9FAFB", "#E5E7EB", pad = 12).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }

                val thumb = createPictureTemplateView(item, sizePx = 110, compact = true)

                val label = TextView(this).apply {
                    text = getString(
                        R.string.menu_item_fmt,
                        item.nosaukums,
                        String.format(Locale.US, "%.2f", item.cena)
                    )
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor("#111827".toColorInt())
                }

                val btnAdd = createSmallAccentButton(getString(R.string.add_item_btn)) {
                    addItemToCart(item)
                }

                rowCard.addView(thumb)
                rowCard.addView(spacerWidth(10))
                rowCard.addView(label, weightParams(1f, endMargin = 8))
                rowCard.addView(btnAdd)
                llMenuList.addView(rowCard)
                llMenuList.addView(spacer(8))
            }
            return
        }
        var i = 0
        while (i < menuItems.size) {
            val pairRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val leftItem = menuItems[i]
            val leftCard = buildGalleryItemCard(leftItem)
            pairRow.addView(leftCard, weightParams(1f, endMargin = 6))

            if (i + 1 < menuItems.size) {
                val rightItem = menuItems[i + 1]
                val rightCard = buildGalleryItemCard(rightItem)
                pairRow.addView(rightCard, weightParams(1f, startMargin = 6))
            } else {
                pairRow.addView(View(this), weightParams(1f, startMargin = 6))
            }

            llMenuList.addView(pairRow)
            llMenuList.addView(spacer(10))
            i += 2
        }
    }

    private fun buildGalleryItemCard(item: MenuItemModel): LinearLayout {
        val itemCard = createCard("#F9FAFB", "#E5E7EB", pad = 12).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val photoTemplate = createPictureTemplateView(item, sizePx = 220, compact = false)
        itemCard.addView(photoTemplate)
        itemCard.addView(spacer(8))

        itemCard.addView(TextView(this).apply {
            text = item.nosaukums
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
            setPadding(0, 0, 0, 2)
        })

        itemCard.addView(TextView(this).apply {
            text = getString(R.string.price_euro_fmt, String.format(Locale.US, "%.2f", item.cena))
            textSize = 13f
            setTextColor("#374151".toColorInt())
            setPadding(0, 0, 0, 8)
        })

        itemCard.addView(createSmallAccentButton(getString(R.string.add_item_btn)) {
            addItemToCart(item)
        })

        return itemCard
    }

    private fun addItemToCart(item: MenuItemModel) {
        val existing = cart[item.id]
        if (existing == null) {
            cart[item.id] = CartEntry(item, 1)
        } else {
            existing.daudzums += 1
        }
        refreshCartSummary()
    }
    private fun createPictureTemplateView(
        item: MenuItemModel,
        sizePx: Int,
        compact: Boolean
    ): View {
        val resId = resolveMenuDrawableResId(item.nosaukums)
        if (resId != 0) {
            return android.widget.ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                setImageResource(resId)
            }
        }

        val placeholderBg = GradientDrawable().apply {
            setColor("#E5E7EB".toColorInt())
            cornerRadius = 18f
            setStroke(2, "#9CA3AF".toColorInt())
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = placeholderBg
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            setPadding(8, 8, 8, 8)
            addView(TextView(this@MainActivity).apply {
                text = if (compact) {
                    getString(R.string.photo_template_short)
                } else {
                    getString(R.string.photo_template_label, item.kategorija)
                }
                textSize = if (compact) 10f else 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor("#374151".toColorInt())
                gravity = Gravity.CENTER
            })
        }
    }

    @DrawableRes
    private fun resolveMenuDrawableResId(dishName: String): Int {
        val normalized = dishName.lowercase(Locale.getDefault())
        return when {
            "kartupeļ" in normalized -> R.drawable.dish_kartupeli
            "vista ar dārzeņ" in normalized -> R.drawable.dish_vista_darzeni
            "karij" in normalized -> R.drawable.dish_vista_karijs
            "paprik" in normalized -> R.drawable.dish_paprika
            "ķirbju" in normalized -> R.drawable.dish_kirbju_biezenis
            "garnel" in normalized -> R.drawable.dish_garneles
            else -> 0
        }
    }

    private fun spacerWidth(widthPx: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(widthPx, LinearLayout.LayoutParams.MATCH_PARENT)
        }
    }

    private fun refreshCartSummary() {
        if (cart.isEmpty()) {
            tvCartSummary.text = getString(R.string.cart_empty)
            return
        }
        val details = cart.values.joinToString("\n") {
            "• ${it.menuItem.nosaukums} x${it.daudzums} = ${String.format(Locale.US, "%.2f", it.starpsumma)} €"
        }
        val total = cart.values.sumOf { it.starpsumma }
        tvCartSummary.text = getString(
            R.string.cart_summary_fmt,
            details,
            String.format(Locale.US, "%.2f", total)
        )
    }

    private fun buildUserOrdersCard(): LinearLayout {
        val card = createCard("#FFFFFF", "#E5E7EB")

        card.addView(TextView(this).apply {
            text = getString(R.string.user_section3_title)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        })
        card.addView(spacer(12))

        llActiveOrderCard = createCard("#F8FAFC", "#CBD5E1", pad = 16)
        card.addView(llActiveOrderCard)

        card.addView(spacer(14))

        val payRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnPayOk = createPrimaryButton(getString(R.string.pay_ok_btn)) {
            val orderId = selectedOrderId ?: return@createPrimaryButton
            val active = orders.find { it.pasutijumsId == orderId }
            val msg = dbHelper.processPayment(orderId, "Bankas pārskaitījums (Simulācija)", true)
            val extra = active?.let {
                val p = computeTimePeriod(it.apmeklejumaLaiks)
                "\nPlānotais gatavošanas un pabeigšanas periods: ${p.startPrep} – ${p.endComplete}."
            } ?: ""
            Toast.makeText(this@MainActivity, msg + extra, Toast.LENGTH_LONG).show()
            refreshOrdersViews()
        }

        val btnPayFail = createDangerButton(getString(R.string.pay_fail_btn)) {
            val orderId = selectedOrderId ?: return@createDangerButton
            val msg = dbHelper.processPayment(orderId, "Bankas pārskaitījums (Simulācija)", false)
            selectedOrderId = null
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
            refreshOrdersViews()
        }

        val btnArrived = createSecondaryButton(getString(R.string.status_arrived_btn)) {
            val orderId = selectedOrderId ?: return@createSecondaryButton
            if (dbHelper.markClientArrived(orderId)) {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.notify_client_arrived, orderId),
                    Toast.LENGTH_SHORT
                ).show()
                refreshOrdersViews()
            }
        }

        payRow.addView(btnPayOk, weightParams(1f, endMargin = 6))
        payRow.addView(btnPayFail, weightParams(1f, startMargin = 3, endMargin = 3))
        payRow.addView(btnArrived, weightParams(1f, startMargin = 6))
        card.addView(payRow)

        return card
    }

    private fun refreshOrdersViews() {
        orders = dbHelper.getAllOrdersWithDetails()

        val latestClientOrder = orders.firstOrNull { order ->
            !order.klientsIeradies && !order.statuss.equals("NODOTS", ignoreCase = true)
        }
        val currentSelectionValid = selectedOrderId != null && orders.any { it.pasutijumsId == selectedOrderId }
        if (!currentSelectionValid) {
            selectedOrderId = orders.firstOrNull { !it.statuss.equals("NODOTS", ignoreCase = true) }?.pasutijumsId
                ?: orders.firstOrNull()?.pasutijumsId
        }

        val clientDisplayOrder = latestClientOrder
        renderModernActiveOrderCard(clientDisplayOrder)

        if (::tvWorkerSelectedBanner.isInitialized && ::llWorkerQueueCards.isInitialized) {
            val workerTarget = orders.find { it.pasutijumsId == selectedOrderId } ?: orders.firstOrNull()
            tvWorkerSelectedBanner.text = if (workerTarget != null) {
                val p = computeTimePeriod(workerTarget.apmeklejumaLaiks)
                val paidLabel = if (isOrderPaid(workerTarget)) {
                    getString(R.string.paid_yes)
                } else {
                    getString(R.string.paid_no)
                }
                getString(
                    R.string.worker_selected_fmt,
                    workerTarget.pasutijumsId,
                    workerTarget.statuss,
                    paidLabel,
                    p.startPrep,
                    p.endComplete
                )
            } else {
                getString(R.string.no_active_order)
            }

            renderWorkerQueueCards(orders)
        }
    }

    private fun renderWorkerQueueCards(allOrders: List<OrderSummaryModel>) {
        llWorkerQueueCards.removeAllViews()

        if (allOrders.isEmpty()) {
            val emptyBox = createCard("#F9FAFB", "#E5E7EB", pad = 14)
            emptyBox.addView(TextView(this).apply {
                text = getString(R.string.db_no_orders)
                textSize = 13f
                setTextColor("#4B5563".toColorInt())
            })
            llWorkerQueueCards.addView(emptyBox)
            return
        }

        for (o in allOrders) {
            val isSelected = o.pasutijumsId == selectedOrderId
            val paid = isOrderPaid(o)
            val period = computeTimePeriod(o.apmeklejumaLaiks)
            val (badgeBg, badgeFg, stepIndex) = when (o.statuss.uppercase(Locale.US)) {
                "GAIDA_APMAKSU" -> Triple("#FEF3C7", "#92400E", 1)
                "APMAKSATS" -> Triple("#DBEAFE", "#1E40AF", 2)
                "GATAVOJAS" -> Triple("#E0E7FF", "#3730A3", 3)
                "GATAVS" -> Triple("#DCFCE7", "#166534", 4)
                else -> Triple("#E5E7EB", "#374151", 2)
            }

            val qCard = createCard(
                bgHex = if (isSelected) "#EFF6FF" else "#F9FAFB",
                strokeHex = if (isSelected) "#2563EB" else "#E5E7EB",
                pad = 14
            ).apply {
                setOnClickListener {
                    selectedOrderId = o.pasutijumsId
                    refreshOrdersViews()
                }
            }

            val topRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(TextView(this).apply {
                text = getString(R.string.order_number_title, o.pasutijumsId)
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor("#111827".toColorInt())
            }, weightParams(1f, endMargin = 6))

            topRow.addView(
                createBadge(
                    if (paid) getString(R.string.badge_paid) else getString(R.string.badge_unpaid),
                    if (paid) "#DCFCE7" else "#FEE2E2",
                    if (paid) "#166534" else "#991B1B"
                )
            )
            qCard.addView(spacerWidth(6))
            qCard.addView(createBadge(o.statuss, badgeBg, badgeFg))
            qCard.addView(topRow)

            qCard.addView(spacer(6))
            qCard.addView(TextView(this).apply {
                val arrivalTxt = if (o.klientsIeradies) {
                    getString(R.string.arrived_yes)
                } else {
                    getString(R.string.arrived_no)
                }
                text = getString(
                    R.string.worker_card_meta_fmt,
                    o.ednicaNosaukums,
                    String.format(Locale.US, "%.2f", o.kopsumma),
                    arrivalTxt
                )
                textSize = 13f
                setTextColor("#374151".toColorInt())
            })

            qCard.addView(spacer(10))

            val pillsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pillsRow.addView(
                createTimePill(getString(R.string.pill_prep_start), period.startPrep, "#EEF2FF", "#3730A3"),
                weightParams(1f, endMargin = 6)
            )
            pillsRow.addView(
                createTimePill(getString(R.string.pill_visit), o.apmeklejumaLaiks, "#F0FDF4", "#166534"),
                weightParams(1f, startMargin = 3, endMargin = 3)
            )
            pillsRow.addView(
                createTimePill(getString(R.string.pill_complete_by), period.endComplete, "#FEF3C7", "#92400E"),
                weightParams(1f, startMargin = 6)
            )
            qCard.addView(pillsRow)

            qCard.addView(spacer(10))

            val progressBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (s in 1..4) {
                progressBar.addView(View(this).apply {
                    background = GradientDrawable().apply {
                        setColor((if (s <= stepIndex) "#16A34A" else "#E5E7EB").toColorInt())
                        cornerRadius = 12f
                    }
                    layoutParams = LinearLayout.LayoutParams(0, 12, 1f).apply {
                        if (s > 1) marginStart = 6
                    }
                })
            }
            qCard.addView(progressBar)

            qCard.addView(spacer(8))
            qCard.addView(TextView(this).apply {
                text = getString(R.string.order_items_label, o.precesTeksts)
                textSize = 12f
                setTextColor("#1F2937".toColorInt())
            })

            llWorkerQueueCards.addView(qCard)
            llWorkerQueueCards.addView(spacer(10))
        }
    }

    private fun renderModernActiveOrderCard(order: OrderSummaryModel?) {
        llActiveOrderCard.removeAllViews()

        if (order == null) {
            llActiveOrderCard.addView(createBadge(getString(R.string.badge_idle), "#E5E7EB", "#374151"))
            llActiveOrderCard.addView(spacer(10))
            llActiveOrderCard.addView(TextView(this).apply {
                text = getString(R.string.no_active_order)
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor("#111827".toColorInt())
            })
            llActiveOrderCard.addView(spacer(4))
            llActiveOrderCard.addView(TextView(this).apply {
                text = getString(R.string.no_active_order_period)
                textSize = 13f
                setTextColor("#6B7280".toColorInt())
            })
            return
        }

        val isReadyForPickup = order.statuss.equals("GATAVS", ignoreCase = true)
        val period = computeTimePeriod(order.apmeklejumaLaiks)
        val (badgeBg, badgeFg, stepIndex) = when (order.statuss.uppercase(Locale.US)) {
            "GAIDA_APMAKSU" -> Triple("#FEF3C7", "#92400E", 1)
            "APMAKSATS" -> Triple("#DBEAFE", "#1E40AF", 2)
            "GATAVOJAS" -> Triple("#E0E7FF", "#3730A3", 3)
            "GATAVS" -> Triple("#DCFCE7", "#166534", 4)
            else -> Triple("#E5E7EB", "#374151", 2)
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(TextView(this).apply {
            text = getString(R.string.order_number_title, order.pasutijumsId)
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        }, weightParams(1f, endMargin = 8))

        topRow.addView(createBadge(order.statuss, badgeBg, badgeFg))
        llActiveOrderCard.addView(topRow)

        llActiveOrderCard.addView(spacer(6))

        llActiveOrderCard.addView(TextView(this).apply {
            text = getString(
                R.string.order_canteen_total_fmt,
                order.ednicaNosaukums,
                String.format(Locale.US, "%.2f", order.kopsumma)
            )
            textSize = 14f
            setTextColor("#374151".toColorInt())
        })

        llActiveOrderCard.addView(spacer(12))

        val windowRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        windowRow.addView(
            createTimePill(getString(R.string.pill_prep_start), period.startPrep, "#EEF2FF", "#3730A3"),
            weightParams(1f, endMargin = 6)
        )
        windowRow.addView(
            createTimePill(getString(R.string.pill_visit), order.apmeklejumaLaiks, "#F0FDF4", "#166534"),
            weightParams(1f, startMargin = 3, endMargin = 3)
        )
        windowRow.addView(
            createTimePill(getString(R.string.pill_complete_by), period.endComplete, "#FEF3C7", "#92400E"),
            weightParams(1f, startMargin = 6)
        )
        llActiveOrderCard.addView(windowRow)

        llActiveOrderCard.addView(spacer(12))

        val progressBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (s in 1..4) {
            val activeSegment = s <= stepIndex
            val segView = View(this).apply {
                background = GradientDrawable().apply {
                    setColor((if (activeSegment) "#16A34A" else "#E5E7EB").toColorInt())
                    cornerRadius = 12f
                }
                layoutParams = LinearLayout.LayoutParams(0, 14, 1f).apply {
                    if (s > 1) marginStart = 6
                }
            }
            progressBar.addView(segView)
        }
        llActiveOrderCard.addView(progressBar)

        llActiveOrderCard.addView(spacer(8))

        llActiveOrderCard.addView(TextView(this).apply {
            text = when (order.statuss.uppercase(Locale.US)) {
                "GAIDA_APMAKSU" -> getString(R.string.stage_hint_pending_pay)
                "APMAKSATS" -> getString(R.string.stage_hint_paid_queued, period.startPrep, period.endComplete)
                "GATAVOJAS" -> getString(R.string.stage_hint_preparing, period.startPrep, period.endComplete)
                "GATAVS" -> getString(R.string.stage_hint_ready_confirm_arrival)
                else -> getString(R.string.stage_hint_ready_period, period.startPrep, period.endComplete)
            }
            textSize = 13f
            typeface = if (isReadyForPickup) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setTextColor((if (isReadyForPickup) "#166534" else "#4B5563").toColorInt())
        })

        llActiveOrderCard.addView(spacer(10))

        val itemsBox = createCard("#FFFFFF", "#E5E7EB", pad = 10)
        itemsBox.addView(TextView(this).apply {
            text = getString(R.string.order_items_label, order.precesTeksts)
            textSize = 13f
            setTextColor("#1F2937".toColorInt())
        })
        llActiveOrderCard.addView(itemsBox)
    }

    private fun createBadge(label: String, bgHex: String, textHex: String): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textHex.toColorInt())
            background = GradientDrawable().apply {
                setColor(bgHex.toColorInt())
                cornerRadius = 999f
            }
            setPadding(20, 8, 20, 8)
        }
    }

    private fun createTimePill(title: String, value: String, bgHex: String, accentHex: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor(bgHex.toColorInt())
                cornerRadius = 16f
            }
            setPadding(10, 10, 10, 10)
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 10f
                setTextColor(accentHex.toColorInt())
            })
            addView(TextView(this@MainActivity).apply {
                text = value
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor("#111827".toColorInt())
                setPadding(0, 2, 0, 0)
            })
        }
    }

    private fun buildRestaurantWorkerUi(): LinearLayout {
        val card = createCard("#FFFFFF", "#E5E7EB")

        card.addView(TextView(this).apply {
            text = getString(R.string.worker_title)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        })
        card.addView(TextView(this).apply {
            text = getString(R.string.worker_subtitle)
            textSize = 13f
            setTextColor("#6B7280".toColorInt())
            setPadding(0, 4, 0, 12)
        })

        tvWorkerSelectedBanner = TextView(this).apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#1E3A8A".toColorInt())
            setPadding(0, 0, 0, 10)
        }
        card.addView(tvWorkerSelectedBanner)

        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val btnStartPrep = createSecondaryButton(getString(R.string.status_prep_btn)) {
            val orderId = selectedOrderId ?: return@createSecondaryButton
            val active = orders.find { it.pasutijumsId == orderId } ?: return@createSecondaryButton

            if (!canStartPreparing(active)) {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.toast_must_pay_before_prep, orderId, active.statuss),
                    Toast.LENGTH_LONG
                ).show()
                return@createSecondaryButton
            }

            if (dbHelper.updateOrderStatus(orderId, "GATAVOJAS")) {
                val p = computeTimePeriod(active.apmeklejumaLaiks)
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.notify_prep_started, orderId, p.startPrep, p.endComplete),
                    Toast.LENGTH_LONG
                ).show()
                refreshOrdersViews()
            }
        }

        val btnComplete = createPrimaryButton(getString(R.string.status_ready_btn)) {
            val orderId = selectedOrderId ?: return@createPrimaryButton
            val active = orders.find { it.pasutijumsId == orderId } ?: return@createPrimaryButton

            if (!isOrderPaid(active)) {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.toast_must_pay_before_prep, orderId, active.statuss),
                    Toast.LENGTH_LONG
                ).show()
                return@createPrimaryButton
            }

            if (dbHelper.updateOrderStatus(orderId, "GATAVS")) {
                val p = computeTimePeriod(active.apmeklejumaLaiks)
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.notify_order_completed, orderId, p.startPrep, p.endComplete),
                    Toast.LENGTH_LONG
                ).show()
                refreshOrdersViews()
            }
        }

        actionRow.addView(btnStartPrep, weightParams(1f, endMargin = 8))
        actionRow.addView(btnComplete, weightParams(1f, startMargin = 8))
        card.addView(actionRow)

        card.addView(spacer(14))

        llWorkerQueueCards = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        card.addView(llWorkerQueueCards)

        return card
    }

    private fun isOrderPaid(order: OrderSummaryModel): Boolean {
        val status = order.statuss.uppercase(Locale.US)
        return status == "APMAKSATS" ||
                status == "GATAVOJAS" ||
                status == "GATAVS" ||
                status == "NODOTS"
    }

    private fun canStartPreparing(order: OrderSummaryModel): Boolean {
        return isOrderPaid(order) && !order.statuss.equals("NODOTS", ignoreCase = true)
    }

    private fun buildSystemAdminUi(): LinearLayout {
        val card = createCard("#FFFFFF", "#E5E7EB")

        card.addView(TextView(this).apply {
            text = getString(R.string.admin_title)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        })
        card.addView(TextView(this).apply {
            text = getString(R.string.admin_subtitle)
            textSize = 13f
            setTextColor("#6B7280".toColorInt())
            setPadding(0, 4, 0, 12)
        })

        val editBox = createCard("#F9FAFB", "#E5E7EB", pad = 14)
        editBox.addView(TextView(this).apply {
            text = getString(R.string.admin_edit_section)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        })
        editBox.addView(spacer(8))

        spAdminEdnica = Spinner(this)
        spAdminEdnica.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position in ednicas.indices) {
                    populateAdminEditFields(ednicas[position])
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        editBox.addView(spAdminEdnica)
        editBox.addView(spacer(8))

        etAdminEditName = EditText(this).apply { hint = getString(R.string.hint_canteen_name) }
        etAdminEditAddress = EditText(this).apply { hint = getString(R.string.hint_canteen_address) }
        etAdminEditHours = EditText(this).apply { hint = getString(R.string.hint_canteen_hours) }

        editBox.addView(etAdminEditName)
        editBox.addView(etAdminEditAddress)
        editBox.addView(etAdminEditHours)
        editBox.addView(spacer(8))

        val editBtnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnSaveEdit = createPrimaryButton(getString(R.string.admin_save_btn)) {
            val idx = spAdminEdnica.selectedItemPosition
            if (idx !in ednicas.indices) return@createPrimaryButton
            val target = ednicas[idx]
            val (ok, msg) = dbHelper.updateEdnicaDetails(
                ednicaId = target.ednicaId,
                nosaukums = etAdminEditName.text.toString(),
                adrese = etAdminEditAddress.text.toString(),
                darbaLaiks = etAdminEditHours.text.toString()
            )
            tvAdminStatus.text = msg
            if (ok) {
                reloadEdnicasAndSync(keepSelectedId = target.ednicaId)
            }
        }

        val btnDelete = createDangerButton(getString(R.string.admin_delete_btn)) {
            val idx = spAdminEdnica.selectedItemPosition
            if (idx !in ednicas.indices) return@createDangerButton
            val target = ednicas[idx]
            val (ok, msg) = dbHelper.deleteEdnicaById(target.ednicaId)
            tvAdminStatus.text = msg
            if (ok) {
                reloadEdnicasAndSync(keepSelectedId = null)
            }
        }

        editBtnRow.addView(btnSaveEdit, weightParams(1f, endMargin = 8))
        editBtnRow.addView(btnDelete, weightParams(1f, startMargin = 8))
        editBox.addView(editBtnRow)
        card.addView(editBox)

        card.addView(spacer(14))

        val addBox = createCard("#F9FAFB", "#E5E7EB", pad = 14)
        addBox.addView(TextView(this).apply {
            text = getString(R.string.admin_add_section)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor("#111827".toColorInt())
        })
        addBox.addView(spacer(8))

        etNewEdnicaName = EditText(this).apply { hint = getString(R.string.hint_canteen_name) }
        etNewEdnicaAddress = EditText(this).apply { hint = getString(R.string.hint_canteen_address) }
        etNewEdnicaHours = EditText(this).apply {
            hint = getString(R.string.hint_canteen_hours)
            setText("08:30-17:00")
        }

        addBox.addView(etNewEdnicaName)
        addBox.addView(etNewEdnicaAddress)
        addBox.addView(etNewEdnicaHours)
        addBox.addView(spacer(8))

        val btnAddCanteen = createSmallAccentButton(getString(R.string.admin_add_btn)) {
            val (ok, msg) = dbHelper.insertEdnica(
                nosaukums = etNewEdnicaName.text.toString(),
                adrese = etNewEdnicaAddress.text.toString(),
                darbaLaiks = etNewEdnicaHours.text.toString()
            )
            tvAdminStatus.text = msg
            if (ok) {
                etNewEdnicaName.text.clear()
                etNewEdnicaAddress.text.clear()
                reloadEdnicasAndSync(keepSelectedId = selectedEdnica?.ednicaId)
            }
        }
        addBox.addView(btnAddCanteen)
        card.addView(addBox)

        tvAdminStatus = TextView(this).apply {
            textSize = 13f
            setTextColor("#1E3A8A".toColorInt())
            setPadding(0, 12, 0, 0)
        }
        card.addView(tvAdminStatus)

        return card
    }

    private fun populateAdminEditFields(ednica: EdnicaModel) {
        etAdminEditName.setText(ednica.nosaukums)
        etAdminEditAddress.setText(ednica.adrese)
        etAdminEditHours.setText(ednica.darbaLaiks)
    }

    private data class OrderTimePeriod(
        val startPrep: String,
        val endComplete: String
    )

    private fun computeTimePeriod(visitTimeHhMm: String): OrderTimePeriod {
        val regex = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")
        if (!regex.matches(visitTimeHhMm.trim())) {
            return OrderTimePeriod("12:00", "12:30")
        }
        val (h, m) = visitTimeHhMm.trim().split(":").map { it.toInt() }
        val visitMin = h * 60 + m
        val day = 24 * 60
        val prepStart = ((visitMin - 15) % day + day) % day
        val completeEnd = (visitMin + 15) % day
        return OrderTimePeriod(
            startPrep = formatMinutes(prepStart),
            endComplete = formatMinutes(completeEnd)
        )
    }

    private fun formatMinutes(minutesOfDay: Int): String {
        val h = (minutesOfDay / 60) % 24
        val m = minutesOfDay % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun createCard(bgHex: String, strokeHex: String, pad: Int = 20): LinearLayout {
        val drawable = GradientDrawable().apply {
            setColor(bgHex.toColorInt())
            cornerRadius = 28f
            setStroke(2, strokeHex.toColorInt())
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = drawable
            setPadding(pad, pad, pad, pad)
        }
    }

    private fun createTabButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            setOnClickListener { onClick() }
        }
    }

    private fun styleTab(button: Button, active: Boolean) {
        val bg = GradientDrawable().apply {
            setColor((if (active) "#2563EB" else "#FFFFFF").toColorInt())
            cornerRadius = 22f
            setStroke(2, (if (active) "#2563EB" else "#D1D5DB").toColorInt())
        }
        button.background = bg
        button.setTextColor((if (active) "#FFFFFF" else "#1F2937").toColorInt())
        button.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun createPrimaryButton(label: String, onClick: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor("#16A34A".toColorInt())
            cornerRadius = 22f
        }
        return Button(this).apply {
            text = label
            isAllCaps = false
            background = bg
            setTextColor("#FFFFFF".toColorInt())
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { onClick() }
        }
    }

    private fun createSecondaryButton(label: String, onClick: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor("#F3F4F6".toColorInt())
            cornerRadius = 20f
            setStroke(2, "#D1D5DB".toColorInt())
        }
        return Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            background = bg
            setTextColor("#111827".toColorInt())
            setOnClickListener { onClick() }
        }
    }

    private fun createSmallAccentButton(label: String, onClick: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor("#2563EB".toColorInt())
            cornerRadius = 18f
        }
        return Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            background = bg
            setTextColor("#FFFFFF".toColorInt())
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { onClick() }
        }
    }

    private fun createDangerButton(label: String, onClick: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor("#DC2626".toColorInt())
            cornerRadius = 22f
        }
        return Button(this).apply {
            text = label
            isAllCaps = false
            background = bg
            setTextColor("#FFFFFF".toColorInt())
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { onClick() }
        }
    }

    private fun weightParams(
        weight: Float,
        startMargin: Int = 0,
        endMargin: Int = 0
    ): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight).apply {
            marginStart = startMargin
            marginEnd = endMargin
        }
    }

    private fun spacer(heightPx: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                heightPx
            )
        }
    }
}