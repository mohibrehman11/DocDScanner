package app.docscanner.idcard.ocr.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.docscanner.idcard.ocr.ads.AdManager
import app.docscanner.idcard.ocr.ads.ConsentManager
import app.docscanner.idcard.ocr.presentation.detail.DocumentDetailScreen
import app.docscanner.idcard.ocr.presentation.home.HomeScreen
import app.docscanner.idcard.ocr.presentation.idcard.IdCardWizardScreen
import app.docscanner.idcard.ocr.presentation.settings.SettingsScreen
import app.docscanner.idcard.ocr.presentation.tools.ToolsScreen

object Routes {
    const val HOME = "home"
    const val ID_CARD_WIZARD = "id_card_wizard"
    const val TOOLS = "tools"
    const val SETTINGS = "settings"
    const val DOCUMENT_DETAIL = "document_detail/{documentId}"

    fun documentDetail(documentId: Long): String = "document_detail/$documentId"
}

@Composable
fun DocScannerNavGraph(
    adManager: AdManager,
    consentManager: ConsentManager,
    canRequestAds: Boolean,
    isAdFreeActive: Boolean
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                canRequestAds = canRequestAds,
                isAdFreeActive = isAdFreeActive,
                onOpenDocument = { id ->
                    navController.navigate(Routes.documentDetail(id))
                },
                onOpenIdCardWizard = {
                    navController.navigate(Routes.ID_CARD_WIZARD)
                },
                onOpenTools = {
                    navController.navigate(Routes.TOOLS)
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(Routes.ID_CARD_WIZARD) {
            IdCardWizardScreen(
                onBack = { navController.popBackStack() },
                onDocumentCreated = { docId ->
                    navController.navigate(Routes.documentDetail(docId)) {
                        popUpTo(Routes.ID_CARD_WIZARD) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Routes.DOCUMENT_DETAIL,
            arguments = listOf(navArgument("documentId") { type = NavType.LongType })
        ) {
            DocumentDetailScreen(
                adManager = adManager,
                isAdFreeActive = isAdFreeActive,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.TOOLS) {
            ToolsScreen(
                adManager = adManager,
                isAdFreeActive = isAdFreeActive,
                onBack = { navController.popBackStack() },
                onOpenIdCardWizard = {
                    navController.navigate(Routes.ID_CARD_WIZARD)
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                adManager = adManager,
                consentManager = consentManager,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
