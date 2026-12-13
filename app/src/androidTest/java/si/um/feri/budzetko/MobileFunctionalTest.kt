package si.um.feri.budzetko

import android.net.ConnectivityManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import si.um.feri.budzetko.data.database.AppDatabase
import si.um.feri.budzetko.data.entity.CategoryEntity
import si.um.feri.budzetko.data.entity.UserEntity
import si.um.feri.budzetko.data.entity.SyncStatus
import si.um.feri.budzetko.data.repository.FirestoreRepository
import java.util.UUID
import java.util.regex.Pattern

class MobileFunctionalTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private lateinit var auth: FirebaseAuth

    @Before
    fun connectToLocalFirebase() {
        check(context.packageName == "si.um.feri.budzetko.mobiletest")
        val app = FirebaseApp.getApps(context).firstOrNull()
        if (app == null) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:123456789:android:abc123")
                    .setApiKey("fake-api-key")
                    .setProjectId("demo-budzetko")
                    .build()
            )
            FirebaseAuth.getInstance().useEmulator("10.0.2.2", 49098)
            FirebaseFirestore.getInstance().useEmulator("10.0.2.2", 48081)
        }
        auth = FirebaseAuth.getInstance()
    }

    private fun prepareAccount(vararg categories: String) = runBlocking {
        withTimeout(20_000) {
            auth.signOut()
            val email = "test-${UUID.randomUUID()}@example.test"
            val user = auth.createUserWithEmailAndPassword(email, "MobileTest123!").await().user!!
            val db = AppDatabase.getDatabase(context)
            db.userDao().upsertUser(UserEntity(user.uid, email, "Test"))
            categories.forEach { name ->
                val category = CategoryEntity(name = name, userId = user.uid, syncStatus = SyncStatus.SYNCED)
                val id = db.categoryDao().insertCategory(category)
                FirestoreRepository().saveCategory(category.copy(id = id))
            }
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        ui.waitUntil(12_000) { ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun click(label: String) {
        val matcher = hasText(label) and hasClickAction()
        waitFor(matcher)
        val button = ui.onAllNodes(matcher).onFirst()
        button.performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun tapTag(tag: String) {
        ui.onNodeWithTag(tag, useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun budgetButton(tag: String) {
        ui.onNodeWithTag("budget_form", useUnmergedTree = true).performScrollToNode(hasTestTag(tag))
        tapTag(tag)
    }

    private fun addExpense(description: String, amount: String) {
        ui.onNode(hasSetTextAction() and hasText("Znesek", substring = true)).performTextInput(amount)
        ui.onNode(hasSetTextAction() and hasText("Opis")).performTextInput(description)
        tapTag("expense_category_Hrana")
        tapTag("expense_save")
        waitFor(hasText("Skupaj porabljeno"))
    }

    private fun assertExpense(description: String, amount: String) {
        val navigation = hasContentDescription("Budget")
        if (!ui.onNodeWithText("Transakcije").isDisplayed()) {
            waitFor(navigation)
            ui.onNode(navigation).performClick()
        }
        try {
            waitFor(hasText(description))
        } catch (e: ComposeTimeoutException) {
            throw AssertionError(ui.onRoot().printToString(), e)
        }
        ui.onAllNodesWithText(description).assertCountEquals(1)
        val formatted = hasText(amount, substring = true) or hasText(amount.replace(',', '.'), substring = true)
        ui.onAllNodes(formatted).assertCountEquals(2)
        ui.onNodeWithText("Skupaj porabljeno").assertIsDisplayed()
    }

    private fun assertOffline() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        assertNull("Naprava mora biti brez povezave", connectivity.activeNetwork)
    }

    @Test
    fun tp01SaveOffline() {
        prepareAccount("Hrana")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor(hasContentDescription("Dodaj strošek"))
            device.executeShellCommand("cmd connectivity airplane-mode enable")
            ui.waitUntil(12_000) {
                context.getSystemService(ConnectivityManager::class.java).activeNetwork == null
            }
            ui.onNodeWithContentDescription("Dodaj strošek").performClick()
            addExpense("Kosilo", "12.50")
            assertExpense("Kosilo", "12,50")
        }
    }

    @Test
    fun tp01VerifyAfterProcessRestart() {
        assertOffline()
        ActivityScenario.launch(MainActivity::class.java).use { assertExpense("Kosilo", "12,50") }
    }

    @Test
    fun tp02CameraPermissionDenied() {
        prepareAccount("Hrana")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor(hasContentDescription("Dodaj strošek"))
            ui.onNodeWithContentDescription("Dodaj strošek").performClick()
            tapTag("receipt_scan")
            val denial = device.wait(
                Until.findObject(By.res(Pattern.compile(".*:id/permission_deny_button"))), 8000
            )
            assertNotNull("Androidov poziv za dovoljenje. Trenutno okno: ${device.currentPackageName}", denial)
            denial.click()
            val message = hasTestTag("expense_message")
            try {
                ui.waitUntil(5000) { ui.onAllNodes(message, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
                ui.onNode(message, useUnmergedTree = true).assertTextEquals("Za skeniranje računa dovoli dostop do kamere.")
            } catch (e: ComposeTimeoutException) {
                throw AssertionError(ui.onAllNodes(isRoot(), useUnmergedTree = true).let { roots ->
                    (0 until roots.fetchSemanticsNodes().size).joinToString("\n") { roots[it].printToString() }
                }, e)
            }
            addExpense("Malica", "8")
            assertExpense("Malica", "8,00")
        }
    }

    @Test
    fun tp03BudgetSlider() {
        prepareAccount("Hrana", "Prevoz")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor(hasContentDescription("Nastavitve"))
            ui.onNodeWithContentDescription("Nastavitve").performClick()
            click("Nastavi mesečni proračun")
            ui.onNode(hasSetTextAction()).performTextInput("1000")
            budgetButton("budget_suggest")
            val edit = hasTestTag("edit_limit_Hrana")
            ui.onNodeWithTag("budget_form", useUnmergedTree = true).performScrollToNode(edit)
            ui.onNode(edit).performClick()
            val slider = ui.onNodeWithTag("limit_slider")
            slider.performTouchInput { swipe(center, centerRight) }
            ui.onNodeWithText("100 %").assertExists()
            ui.onNodeWithText("0 %").assertExists()
            fun currentPercent() = slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
            var target = 0.605f
            repeat(5) {
                val current = currentPercent()
                if (current.toInt() != 60) {
                    slider.performTouchInput {
                        val inset = 10.dp.toPx()
                        val track = width - 2 * inset
                        swipe(Offset(inset + track * current / 100f, center.y), Offset(inset + track * target, center.y))
                    }
                    target = (target + (60.5f - currentPercent()) / 100f).coerceIn(0.1f, 0.9f)
                }
            }
            assertEquals("Odstotek po potegu", 60, currentPercent().toInt())
            ui.onNodeWithText("60 %").assertExists()
            ui.onNodeWithText("40 %").assertExists()
            budgetButton("budget_confirm")
            budgetButton("budget_save")
            val saveConfirmation = hasText("Proračun je shranjen.")
            val budgetForm = ui.onNodeWithTag("budget_form", useUnmergedTree = true)
            ui.waitUntil(15_000) {
                try {
                    budgetForm.performScrollToNode(saveConfirmation)
                    ui.onNode(saveConfirmation, useUnmergedTree = true).isDisplayed()
                } catch (_: AssertionError) {
                    // The save runs asynchronously and the message may not be in the list yet.
                    false
                }
            }
            budgetButton("budget_close")
            click("Nastavi mesečni proračun")
            val form = ui.onNodeWithTag("budget_form", useUnmergedTree = true)
            form.performScrollToNode(hasText("Mesečni limit: 600", substring = true))
            form.performScrollToNode(hasText("Mesečni limit: 400", substring = true))
        }
    }
}
