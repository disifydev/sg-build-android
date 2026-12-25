package ru.sguardo.app

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.sguardo.app.data.Clock
import ru.sguardo.app.data.Fixture
import ru.sguardo.app.data.Load
import ru.sguardo.app.data.Repo
import ru.sguardo.app.ui.BottomNav
import ru.sguardo.app.ui.LocalNav
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.LocalUi
import ru.sguardo.app.ui.Nav
import ru.sguardo.app.ui.OverlayHost
import ru.sguardo.app.ui.Overlays
import ru.sguardo.app.ui.ToastHost
import ru.sguardo.app.ui.UiState
import ru.sguardo.app.ui.screens.AccountScreen
import ru.sguardo.app.ui.screens.ArchiveScreen
import ru.sguardo.app.ui.screens.ChatPreview
import ru.sguardo.app.ui.screens.ChatScreen
import ru.sguardo.app.ui.screens.ClientsScreen
import ru.sguardo.app.ui.screens.EditContactScreen
import ru.sguardo.app.ui.screens.FoldersScreen
import ru.sguardo.app.ui.screens.HomeScreen
import ru.sguardo.app.ui.screens.LessonEditSheet
import ru.sguardo.app.ui.screens.ListsScreen
import ru.sguardo.app.ui.screens.LoginScreen
import ru.sguardo.app.ui.screens.MessagesScreen
import ru.sguardo.app.ui.screens.MoreScreen
import ru.sguardo.app.ui.screens.NewClientSheet
import ru.sguardo.app.ui.screens.NotifsScreen
import ru.sguardo.app.ui.screens.OnboardingScreen
import ru.sguardo.app.ui.screens.PaySheet
import ru.sguardo.app.ui.screens.PaysScreen
import ru.sguardo.app.ui.screens.ProfileScreen
import ru.sguardo.app.ui.screens.ScheduleScreen
import ru.sguardo.app.ui.screens.SecurityScreen
import ru.sguardo.app.ui.screens.SplashScreen
import ru.sguardo.app.ui.screens.StaffScreen
import ru.sguardo.app.ui.screens.askDeleteChat
import ru.sguardo.app.ui.screens.openAttach
import ru.sguardo.app.ui.screens.openMediaPrep
import ru.sguardo.app.ui.screens.PrepItem
import ru.sguardo.app.ui.screens.openLater
import ru.sguardo.app.ui.screens.RecState
import ru.sguardo.app.ui.NoPermissions
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.SgTheme

class TestApp : Application()

/** Снимки экранов в демо-режиме: светлая и тёмная тема, все основные экраны (Roborazzi на JVM, без эмулятора). */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", application = TestApp::class)
class ShotsTest(private val theme: String) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes() = listOf(arrayOf<Any>("light"), arrayOf<Any>("dark"))
    }

    @get:Rule val compose = createComposeRule()
    private lateinit var repo: Repo
    private val ui = UiState()
    private val ov = Overlays()

    @Before fun setUp() {
        if (theme == "dark") RuntimeEnvironment.setQualifiers("+night")
        repo = Repo.demo(ApplicationProvider.getApplicationContext())
        Clock.fixed = Fixture.NOW; Clock.zone = Fixture.ZONE
    }

    private fun shot(name: String, advance: Long = 1500, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SgTheme(theme) {
                CompositionLocalProvider(LocalRepo provides repo, LocalUi provides ui, LocalOv provides ov, LocalNav provides Nav(null, ui)) {
                    Box(Modifier.fillMaxSize().background(Sg.c.surface)) {
                        content()
                        OverlayHost(ov)
                        ToastHost(repo)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(advance)
        compose.onRoot().captureRoboImage("screenshots/$theme/$name.png")
    }

    @Composable private fun Tab(content: @Composable () -> Unit) {
        Column(Modifier.fillMaxSize()) { Box(Modifier.weight(1f)) { content() }; BottomNav() }
    }

    @Test fun s01_splash() = shot("01_splash") { SplashScreen() }
    @Test fun s02_onboarding_notify() = shot("02_onboarding_notify") { OnboardingScreen("notify") }
    @Test fun s03_onboarding_contacts() = shot("03_onboarding_contacts") { OnboardingScreen("contacts") }
    @Test fun s04_login() = shot("04_login") { LoginScreen() }
    @Test fun s05_home_week() { ui.tab = "home"; shot("05_home_week") { Tab { HomeScreen() } } }
    @Test fun s06_home_today() { ui.tab = "home"; ui.period = "today"; shot("06_home_today") { Tab { HomeScreen() } } }
    @Test fun s07_messages() { ui.tab = "msgs"; shot("07_messages") { Tab { MessagesScreen() } } }
    @Test fun s08_messages_archive() { ui.tab = "msgs"; ui.archShown = true; shot("08_messages_archive_row") { Tab { MessagesScreen() } } }
    @Test fun s09_messages_unread() { ui.tab = "msgs"; ui.mf = "unread"; ui.net = "telegram"; shot("09_messages_filter") { Tab { MessagesScreen() } } }
    @Test fun s09b_chats_select() { ui.tab = "msgs"; ui.selMode = true; ui.sel = setOf("maria", "ivan"); shot("09b_chats_select") { Tab { MessagesScreen() } } }
    @Test fun s09c_chats_del2() { ui.tab = "msgs"; ui.selMode = true; ui.sel = setOf("maria", "ivan")
        ov.confirm(ru.sguardo.app.ui.DialogSpec("Удалить 2 чата?", "Чаты исчезнут из Sguardo. У клиентов переписка останется в их мессенджерах.", icon = "trash", buttons = listOf(ru.sguardo.app.ui.DialogBtn("Удалить 2", danger = true) {})))
        shot("09c_chats_delete2") { Tab { MessagesScreen() } } }
    @Test fun s09d_chats_search() { ui.tab = "msgs"; ui.q = "ма"; shot("09d_chats_search") { Tab { MessagesScreen() } } }
    @Test fun s09e_chats_toast() { ui.tab = "msgs"; shot("09e_chats_snackbar", advance = 1800) { Tab { MessagesScreen() }; androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(300); repo.toast("Чат в архиве") { } } } }
    @Test fun s24b_schedule_tab() { ui.tab = "sched"; shot("24b_schedule_tab") { Tab { ScheduleScreen(tab = true) } } }
    @Test fun s10_chat() = shot("10_chat_anna") { ChatScreen("anna") }
    @Test fun s11_chat_preview() { ui.tab = "msgs"; ov.layer = { ChatPreview("maria") { } }; shot("11_chat_preview") { Tab { MessagesScreen() } } }
    @Test fun s12_profile() = shot("12_profile") { ProfileScreen("anna") }
    @Test fun s12b_profile_block() { ru.sguardo.app.ui.screens.askBlock(repo, ov, repo.state.value.conversations.first { it.id == "anna" }); shot("12b_profile_block") { ProfileScreen("anna") } }
    @Test fun s13_profile_book() = shot("13_profile_whatsapp_book") { ProfileScreen("irina") }
    @Test fun s14_edit_contact() = shot("14_edit_contact") { EditContactScreen("anna") }
    @Test fun s15_clients() { ui.tab = "more"; shot("15_clients_all") { ClientsScreen(sub = true) } }
    @Test fun s16_clients_folder() { ui.tab = "clients"; ui.cs = "f4"; shot("16_clients_folder") { Tab { ClientsScreen() } } }
    @Test fun s17_pays() { ui.tab = "pays"; shot("17_pays") { Tab { PaysScreen() } } }
    @Test fun s18_more() { ui.tab = "more"; shot("18_more") { Tab { MoreScreen() } } }
    @Test fun s19_account() = shot("19_account") { AccountScreen() }
    @Test fun s20_staff() = shot("20_staff") { StaffScreen() }
    @Test fun s21_lists() = shot("21_classes_subjects") { ListsScreen() }
    @Test fun s22_folders() = shot("22_folders") { FoldersScreen() }
    @Test fun s23_notifs() = shot("23_notifications") { NotifsScreen() }
    @Test fun s24_schedule() = shot("24_schedule") { ScheduleScreen() }
    @Test fun s25_security() = shot("25_security") { SecurityScreen() }
    @Test fun s26_archive() = shot("26_archive") { ArchiveScreen() }
    @Test fun s27_sheet_newclient() { ui.tab = "clients"; ov.openSheet { NewClientSheet() }; shot("27_sheet_new_client") { Tab { ClientsScreen() } } }
    @Test fun s28_sheet_pay() { ui.tab = "pays"; ov.openSheet { PaySheet("anna", "paid") }; shot("28_sheet_pay") { Tab { PaysScreen() } } }
    @Test fun s29_sheet_lesson() { ov.openSheet { LessonEditSheet(Fixture.TODAY, null, "anna") }; shot("29_sheet_lesson") { ScheduleScreen() } }
    @Test fun s30_dialog_delete() { askDeleteChat(repo, ov, "anna"); shot("30_dialog_delete_chat") { ChatScreen("anna") } }
    @Test fun s31_loading() { repo.load.value = Load.Loading; ui.tab = "msgs"; shot("31_state_loading") { Tab { MessagesScreen() } } }
    @Test fun s33_neterror() { ui.tab = "msgs"; shot("33_neterror", advance = 1800) { Tab { MessagesScreen() }; androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(300); repo.toast("Сервер долго не отвечает") } } }
    @Test fun s32_error() { repo.load.value = Load.Error; repo.state.value = repo.state.value.copy(conversations = emptyList()); ui.tab = "msgs"; shot("32_state_error") { Tab { MessagesScreen() } } }
    @Test fun s33_empty() { repo.state.value = repo.state.value.copy(deals = emptyList()); ui.tab = "pays"; shot("33_state_empty") { Tab { PaysScreen() } } }
    @Test fun s34_offline() { repo.online.value = false; ui.tab = "home"; shot("34_state_offline") { Tab { HomeScreen() } } }
    @Test fun s35_chat_maria() = shot("35_chat_maria") { ChatScreen("maria") }
    @Test fun s35b_chat_scheduled() { repo.schedule("maria", "Пришлю ссылку на оплату завтра утром", ru.sguardo.app.data.Clock.at(Fixture.TODAY.plusDays(1), 10, 0), "завтра в 10:00"); shot("35b_chat_scheduled") { ChatScreen("maria") } }
    @Test fun s36_chat_voice() = shot("36_chat_whatsapp_voice") { ChatScreen("irina", initialReply = "m19") }
    @Test fun s37_msg_context() {
        shot("37_message_menu_pre", advance = 800) { ChatScreen("maria") }
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("А рассрочка есть?").performTouchInput { longClick() }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("screenshots/$theme/37_message_menu.png")
    }
    @Test fun s38_attach() { openAttach(ov, repo, NoPermissions, ApplicationProvider.getApplicationContext(), "anna") {}; shot("38_sheet_attach") { ChatScreen("anna") } }
    @Test fun s38b_media_prep() { openMediaPrep(ov, "anna", listOf(PrepItem(null, "demo:1", "image/jpeg"), PrepItem(null, "demo:3", "image/jpeg"), PrepItem(null, "demo:4", "image/jpeg")), caption = "Домашка на четверг"); shot("38b_media_prep") { ChatScreen("anna") } }
    @Test fun s38c_files_prep() { openMediaPrep(ov, "anna", listOf(PrepItem(null, "Счёт_27_ноября.pdf", "application/pdf"), PrepItem(null, "Конспект.docx", "application/msword")), files = true); shot("38c_files_prep") { ChatScreen("anna") } }
    @Test fun s39b_chat_style() = shot("39b_chat_style") { ru.sguardo.app.ui.screens.ChatStyleScreen() }
    @Test fun s39c_appearance() = shot("39c_appearance") { androidx.compose.runtime.CompositionLocalProvider(ru.sguardo.app.ui.screens.LocalChatStyle provides ru.sguardo.app.ui.screens.rememberChatStyle()) { ru.sguardo.app.ui.screens.AppearanceScreen() } }
    @Test fun s39d_partners() = shot("39d_partners") { ru.sguardo.app.ui.screens.PartnersScreen() }
    @Test fun s27b_new_client_full() = shot("27b_new_client") { ru.sguardo.app.ui.screens.ClientsScreen() }
    @Test fun s39_later() { openLater(ov, repo, ApplicationProvider.getApplicationContext(), "anna", "Пришлю ссылку", null) {}; shot("39_sheet_send_later") { ChatScreen("anna") } }
    @Test fun s40_rec_voice() = shot("40_recording_voice") { ChatScreen("maria", initialRec = RecState(false, System.currentTimeMillis() - 3200).also { it.dx = -30f }) }
    @Test fun s41_rec_circle() = shot("41_recording_circle") { ChatScreen("maria", initialRec = RecState(true, System.currentTimeMillis() - 4000).also { it.locked = true }) }
    // чат v1: пересылка листом, просмотрщик с плёнкой, редактор фото
    @Test fun s42_forward() {
        val ids = listOf(repo.messages("maria").last().id)
        ru.sguardo.app.ui.screens.openForwardV1(ov, repo, "maria", ids) {}
        shot("42_forward_sheet") { ChatScreen("maria") }
    }
    @Test fun s43_viewer() {
        val hit = repo.state.value.conversations.firstNotNullOfOrNull { c -> repo.messages(c.id).firstOrNull { it.kind == "photo" }?.let { c.id to it.id } }
        if (hit != null) ru.sguardo.app.ui.screens.openChatMedia(ov, repo, hit.first, hit.second)
        shot("43_media_viewer") { ChatScreen(hit?.first ?: "anna") }
    }
    @Test fun s44_photo_editor() {
        val b = android.graphics.Bitmap.createBitmap(900, 1200, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(b).drawColor(android.graphics.Color.rgb(120, 170, 190))
        shot("44_photo_editor") { ru.sguardo.app.ui.screens.PhotoEditorV1(b, onCancel = {}) {} }
    }
}
