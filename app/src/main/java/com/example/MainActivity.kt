package com.example

import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.repository.DailyMealsRepository
import com.example.data.repository.ShoppingListRepository
import com.example.domain.logic.HealthAlertEngine
import com.example.domain.model.FoodProduct
import com.example.ui.auth.authStateFlow
import com.example.ui.components.HealthAlertPopUpDialog
import com.example.ui.components.HealthProfileBottomSheet
import com.example.ui.components.HealthierAlternativesBottomSheet
import com.example.ui.components.LogMealToDiaryDialog
import com.example.ui.components.ManualBarcodeDialog
import com.example.ui.components.PendingDiaryTarget
import com.example.ui.components.SearchProductBottomSheet
import com.example.ui.screens.CompareScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MealPhotoScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.ShoppingListRoute
import com.example.ui.theme.NutriCataTheme
import com.example.ui.viewmodel.AlternativesUiState
import com.example.ui.viewmodel.DailyMealsViewModel
import com.example.ui.viewmodel.NutriCataViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

const val ROUTE_SCANNER = "scanner_screen"
const val ROUTE_MEAL_PHOTO = "meal_photo_screen"
const val ROUTE_COMPARE = "compare_screen"
const val ROUTE_SHOPPING_LIST = "shopping_list_screen"
const val ROUTE_HISTORY = "history_screen"

private data class NavTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent before any UI or ViewModel creation
    configureAppCheck(this, intent)

    enableEdgeToEdge()
    setContent {
      NutriCataTheme {
        NutriCataApp()
      }
    }
  }
}

@Composable
fun NutriCataApp(viewModel: NutriCataViewModel = viewModel()) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val view = LocalView.current

  val scanLookupState by viewModel.scanLookupState.collectAsStateWithLifecycle()
  val mealPhotoState by viewModel.mealPhotoState.collectAsStateWithLifecycle()
  val compareProducts by viewModel.compareProducts.collectAsStateWithLifecycle()
  val comparisonResult by viewModel.comparisonResult.collectAsStateWithLifecycle()
  val historyItems by viewModel.historyItems.collectAsStateWithLifecycle()
  val savedComparisons by viewModel.savedComparisons.collectAsStateWithLifecycle()
  val selectedDetail by viewModel.selectedDetailProduct.collectAsStateWithLifecycle()
  val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
  val searchState by viewModel.searchState.collectAsStateWithLifecycle()
  val alternativesState by viewModel.alternativesState.collectAsStateWithLifecycle()
  val healthProfilesState by viewModel.healthProfilesState.collectAsStateWithLifecycle()
  val healthProfile by viewModel.healthProfile.collectAsStateWithLifecycle()
  val pendingAlertPopup by viewModel.pendingAlertPopup.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val firebaseAuth = remember { Firebase.auth }
  val currentUser by
    remember(firebaseAuth) { firebaseAuth.authStateFlow() }.collectAsStateWithLifecycle(initialValue = firebaseAuth.currentUser)
  val shoppingRepository = remember(context) { ShoppingListRepository(context.applicationContext, firebaseAuth) }
  val dailyMealsRepository = remember(context) { DailyMealsRepository(context.applicationContext, firebaseAuth) }
  var pendingProductForList by remember { mutableStateOf<FoodProduct?>(null) }
  var pendingDiaryTarget by remember { mutableStateOf<PendingDiaryTarget?>(null) }

  var showManualDialog by remember { mutableStateOf(false) }
  var showSearchSheet by remember { mutableStateOf(false) }
  var showHealthProfileSheet by remember { mutableStateOf(false) }

  val signedInUser = currentUser
  val dailyMealsViewModel: DailyMealsViewModel? =
    if (signedInUser != null) {
      key(signedInUser.uid) {
        viewModel<DailyMealsViewModel>(
          key = "daily_meals_${signedInUser.uid}",
          factory =
            viewModelFactory {
              initializer {
                DailyMealsViewModel(
                  repository = dailyMealsRepository,
                  currentUserId = signedInUser.uid,
                )
              }
            },
        )
      }
    } else {
      null
    }
  val diaryState = dailyMealsViewModel?.uiState?.collectAsStateWithLifecycle()?.value

  LaunchedEffect(dailyMealsViewModel) {
    dailyMealsViewModel?.messages?.collect { msg ->
      viewModel.notifyMessage(msg)
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(Unit) {
    viewModel.toastEvents.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  LaunchedEffect(pendingAlertPopup) {
    if (pendingAlertPopup != null) {
      val feedback =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
        else HapticFeedbackConstants.LONG_PRESS
      view.performHapticFeedback(feedback)
    }
  }

  val tabs = remember {
    listOf(
      NavTab(
        route = ROUTE_SCANNER,
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Filled.QrCodeScanner,
        unselectedIcon = Icons.Outlined.QrCodeScanner,
        testTag = "scan_tab",
      ),
      NavTab(
        route = ROUTE_MEAL_PHOTO,
        labelRes = R.string.nav_meal_photo,
        selectedIcon = Icons.Filled.Restaurant,
        unselectedIcon = Icons.Outlined.Restaurant,
        testTag = "meal_photo_tab",
      ),
      NavTab(
        route = ROUTE_COMPARE,
        labelRes = R.string.nav_compare,
        selectedIcon = Icons.AutoMirrored.Filled.CompareArrows,
        unselectedIcon = Icons.AutoMirrored.Outlined.CompareArrows,
        testTag = "compare_tab",
      ),
      NavTab(
        route = ROUTE_SHOPPING_LIST,
        labelRes = R.string.nav_shopping_list,
        selectedIcon = Icons.Filled.ShoppingCart,
        unselectedIcon = Icons.Outlined.ShoppingCart,
        testTag = "shopping_list_tab",
      ),
      NavTab(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "history_tab",
      ),
    )
  }

  fun navigateToTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  fun addProductToShoppingList(product: FoodProduct) {
    pendingProductForList = product
    viewModel.closeProductDetail()
    navigateToTab(ROUTE_SHOPPING_LIST)
  }

  val detailEval = selectedDetail
  if (detailEval != null) {
    val detailAlerts = HealthAlertEngine.evaluateAlerts(detailEval, healthProfile)
    ProductDetailScreen(
      evaluation = detailEval,
      alerts = detailAlerts,
      activeAlertCount = healthProfile.activeCount,
      isFamilyMode = healthProfilesState.familyModeEnabled,
      isInCompare = compareProducts.any { it.barcode == detailEval.product.barcode },
      onToggleCompare = { viewModel.toggleProductInCompare(detailEval.product) },
      onAddToShoppingList = { addProductToShoppingList(detailEval.product) },
      onFindAlternatives = { viewModel.findHealthierAlternatives(detailEval.product) },
      onLogToDailyDiary = { pendingDiaryTarget = PendingDiaryTarget.BarcodeProduct(detailEval.product) },
      onOpenHealthProfile = { showHealthProfileSheet = true },
      onBack = { viewModel.closeProductDetail() },
    )
  } else {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 600.dp

      Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
          if (!useRail) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
              tabs.forEach { tab ->
                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                  icon = {
                    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                    if (tab.route == ROUTE_COMPARE && compareProducts.isNotEmpty()) {
                      BadgedBox(
                        badge = {
                          Badge { Text("${compareProducts.size}") }
                        }
                      ) {
                        Icon(icon, contentDescription = stringResource(tab.labelRes))
                      }
                    } else {
                      Icon(icon, contentDescription = stringResource(tab.labelRes))
                    }
                  },
                  label = {
                    Text(
                      text = stringResource(tab.labelRes),
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        },
        containerColor = MaterialTheme.colorScheme.background,
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useRail) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
              tabs.forEach { tab ->
                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                  icon = {
                    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                    if (tab.route == ROUTE_COMPARE && compareProducts.isNotEmpty()) {
                      BadgedBox(
                        badge = { Badge { Text("${compareProducts.size}") } }
                      ) {
                        Icon(icon, contentDescription = stringResource(tab.labelRes))
                      }
                    } else {
                      Icon(icon, contentDescription = stringResource(tab.labelRes))
                    }
                  },
                  label = { Text(stringResource(tab.labelRes)) },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }

          NavHost(
            navController = navController,
            startDestination = ROUTE_SCANNER,
            modifier = Modifier.weight(1f).fillMaxSize(),
          ) {
            composable(ROUTE_SCANNER) {
              ScannerScreen(
                scanLookupState = scanLookupState,
                compareProducts = compareProducts,
                activeAlertCount = healthProfile.activeCount,
                isFamilyMode = healthProfilesState.familyModeEnabled,
                onBarcodeDetected = { viewModel.onBarcodeDetected(it) },
                onDismissResult = { viewModel.dismissScanResult() },
                onOpenManualEntry = { showManualDialog = true },
                onOpenSearch = { showSearchSheet = true },
                onOpenHealthProfile = { showHealthProfileSheet = true },
                onAddToCompare = { viewModel.addProductToCompare(it) },
                onAddToShoppingList = { addProductToShoppingList(it) },
                onFindAlternatives = { viewModel.findHealthierAlternatives(it) },
                onLogToDailyDiary = { pendingDiaryTarget = PendingDiaryTarget.BarcodeProduct(it) },
                onNavigateToCompare = { navigateToTab(ROUTE_COMPARE) },
                onOpenProductDetail = { viewModel.openProductDetail(it) },
                onNotifyMessage = { viewModel.notifyMessage(it) },
              )
            }

            composable(ROUTE_MEAL_PHOTO) {
              MealPhotoScreen(
                mealPhotoState = mealPhotoState,
                activeAlertCount = healthProfile.activeCount,
                isFamilyMode = healthProfilesState.familyModeEnabled,
                auth = firebaseAuth,
                diaryState = diaryState,
                onAnalyzePhoto = { uri, answers, note ->
                  viewModel.analyzeMealPhoto(uri, answers, note)
                },
                onRefineWithGuides = { answers, note ->
                  viewModel.refineMealPhoto(answers, note)
                },
                onLogMealToDiary = { result ->
                  pendingDiaryTarget = PendingDiaryTarget.PhotoMeal(result)
                },
                onDeleteDiaryMeal = { mealId ->
                  dailyMealsViewModel?.deleteMeal(mealId)
                },
                onAuthError = { viewModel.notifyMessage(it) },
                onReset = { viewModel.resetMealPhoto() },
                onOpenHealthProfile = { showHealthProfileSheet = true },
              )
            }

            composable(ROUTE_COMPARE) {
              CompareScreen(
                compareProducts = compareProducts,
                comparisonResult = comparisonResult,
                healthProfile = healthProfile,
                isFamilyMode = healthProfilesState.familyModeEnabled,
                onRemoveProduct = { viewModel.removeFromCompare(it) },
                onClearComparison = { viewModel.clearComparison() },
                onSaveComparison = { viewModel.saveCurrentComparison() },
                onOpenScanner = { navigateToTab(ROUTE_SCANNER) },
                onOpenSearch = { showSearchSheet = true },
                onOpenHealthProfile = { showHealthProfileSheet = true },
                onOpenProductDetail = { viewModel.openProductDetail(it) },
                onAddToShoppingList = { addProductToShoppingList(it) },
                onFindAlternatives = { viewModel.findHealthierAlternatives(it) },
              )
            }

            composable(ROUTE_SHOPPING_LIST) {
              ShoppingListRoute(
                auth = firebaseAuth,
                repository = shoppingRepository,
                healthProfile = healthProfile,
                incomingProductToAdd = pendingProductForList,
                onConsumedIncomingProduct = { pendingProductForList = null },
                onNotifyMessage = { viewModel.notifyMessage(it) },
              )
            }

            composable(ROUTE_HISTORY) {
              HistoryScreen(
                historyItems = historyItems,
                savedComparisons = savedComparisons,
                selectedFilter = historyFilter,
                compareBarcodes = compareProducts.map { it.barcode }.toSet(),
                healthProfile = healthProfile,
                isFamilyMode = healthProfilesState.familyModeEnabled,
                onSelectFilter = { viewModel.setHistoryFilter(it) },
                onToggleCompare = { viewModel.toggleProductInCompare(it) },
                onOpenProductDetail = { viewModel.openProductDetail(it) },
                onDeleteProduct = { viewModel.deleteHistoryProduct(it) },
                onLoadSavedComparison = { saved ->
                  viewModel.loadSavedComparison(saved) {
                    navigateToTab(ROUTE_COMPARE)
                  }
                },
                onDeleteSavedComparison = { viewModel.deleteSavedComparison(it) },
                onNavigateToCompare = { navigateToTab(ROUTE_COMPARE) },
                onOpenScanner = { navigateToTab(ROUTE_SCANNER) },
                onOpenHealthProfile = { showHealthProfileSheet = true },
              )
            }
          }
        }
      }
    }
  }

  val alertPayload = pendingAlertPopup
  if (alertPayload != null) {
    HealthAlertPopUpDialog(
      productName = alertPayload.subjectName,
      alerts = alertPayload.alerts,
      onDismiss = { viewModel.dismissAlertPopup() },
      onOpenSettings = { showHealthProfileSheet = true },
    )
  }

  if (showHealthProfileSheet) {
    HealthProfileBottomSheet(
      profilesState = healthProfilesState,
      onSelectProfile = { viewModel.selectHealthProfile(it) },
      onToggleFamilyMode = { viewModel.setFamilyMode(it) },
      onAddProfile = { viewModel.addHealthProfile(it) },
      onDeleteProfile = { viewModel.deleteHealthProfile(it) },
      onUpdateProfile = { viewModel.updateHealthProfile(it) },
      onDismiss = { showHealthProfileSheet = false },
    )
  }

  if (alternativesState !is AlternativesUiState.Idle) {
    HealthierAlternativesBottomSheet(
      alternativesState = alternativesState,
      onCompareWithAlternative = { target, alt ->
        viewModel.compareTargetWithAlternative(target, alt)
        navigateToTab(ROUTE_COMPARE)
      },
      onOpenDetail = { product ->
        viewModel.dismissAlternatives()
        viewModel.openProductDetail(product)
      },
      onAddToShoppingList = { product ->
        viewModel.dismissAlternatives()
        addProductToShoppingList(product)
      },
      onDismiss = { viewModel.dismissAlternatives() },
    )
  }

  val diaryTarget = pendingDiaryTarget
  if (diaryTarget != null) {
    LogMealToDiaryDialog(
      target = diaryTarget,
      auth = firebaseAuth,
      onAuthError = { viewModel.notifyMessage(it) },
      onConfirmPhoto = { result, mealType ->
        dailyMealsViewModel?.logFromMealAnalysis(result, mealType)
        pendingDiaryTarget = null
      },
      onConfirmProduct = { product, mealType, multiplier ->
        dailyMealsViewModel?.logFromProduct(product, mealType, multiplier)
        pendingDiaryTarget = null
      },
      onDismiss = { pendingDiaryTarget = null },
    )
  }

  if (showManualDialog) {
    ManualBarcodeDialog(
      onDismiss = { showManualDialog = false },
      onSubmitBarcode = { code ->
        showManualDialog = false
        viewModel.lookupBarcode(code)
      },
    )
  }

  if (showSearchSheet) {
    SearchProductBottomSheet(
      searchState = searchState,
      compareBarcodes = compareProducts.map { it.barcode }.toSet(),
      onQueryChange = { viewModel.onSearchQueryChanged(it) },
      onSelectProduct = { product ->
        showSearchSheet = false
        viewModel.clearSearch()
        viewModel.openProductDetail(product)
      },
      onAddToCompare = { product ->
        viewModel.addProductToCompare(product)
      },
      onDismiss = {
        showSearchSheet = false
        viewModel.clearSearch()
      },
    )
  }
}
