package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.ReceiptLineItem
import com.example.data.local.HealthAlertProfile
import com.example.data.repository.ShoppingListRepository
import com.example.domain.model.FoodProduct
import com.example.domain.model.ShoppingItem
import com.example.domain.model.SupermarketSection
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutUser
import com.example.ui.components.AddOrEditShoppingItemDialog
import com.example.ui.components.AiShoppingAssistantBottomSheet
import com.example.ui.components.BudgetEditDialog
import com.example.ui.components.CartCheckInPriceDialog
import com.example.ui.components.PriceHistoryBottomSheet
import com.example.ui.components.ReceiptLoadingDialog
import com.example.ui.components.ReceiptReviewDialog
import com.example.ui.components.ReceiptSourceChooserDialog
import com.example.ui.components.formatEur
import com.example.ui.theme.QualityGradeC
import com.example.ui.theme.QualityGradeCContainer
import com.example.ui.theme.QualityGradeE
import com.example.ui.theme.QualityGradeEContainer
import com.example.ui.viewmodel.AiListSuggestionUiState
import com.example.ui.viewmodel.ReceiptScanUiState
import com.example.ui.viewmodel.ShoppingListUiState
import com.example.ui.viewmodel.ShoppingListViewModel
import com.example.ui.viewmodel.ShoppingStatusFilter
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.io.File

private fun createTempReceiptPhotoUri(context: Context): Uri {
  val dir = File(context.cacheDir, "receipt_photos").apply { mkdirs() }
  val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
  return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
fun ShoppingListRoute(
  auth: FirebaseAuth,
  repository: ShoppingListRepository,
  healthProfile: HealthAlertProfile,
  incomingProductToAdd: FoodProduct?,
  onConsumedIncomingProduct: () -> Unit,
  onNotifyMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val currentUser by
    remember(auth) { auth.authStateFlow() }.collectAsStateWithLifecycle(initialValue = auth.currentUser)

  LaunchedEffect(Unit) {
    if (auth.currentUser == null) {
      attemptAutoSignIn(context, auth)
    }
  }

  val user = currentUser
  if (user == null) {
    ShoppingAuthGateScreen(
      auth = auth,
      hasPendingProduct = incomingProductToAdd != null,
      onAuthError = onNotifyMessage,
      modifier = modifier,
    )
    return
  }

  key(user.uid) {
    val shoppingViewModel: ShoppingListViewModel =
      viewModel(
        key = user.uid,
        factory =
          viewModelFactory {
            initializer {
              ShoppingListViewModel(
                repository = repository,
                currentUserId = user.uid,
              )
            }
          },
      )

    LaunchedEffect(shoppingViewModel) {
      shoppingViewModel.messages.collect { msg ->
        onNotifyMessage(msg)
      }
    }

    val uiState by shoppingViewModel.uiState.collectAsStateWithLifecycle()
    val aiState by shoppingViewModel.aiState.collectAsStateWithLifecycle()
    val receiptState by shoppingViewModel.receiptState.collectAsStateWithLifecycle()

    if (incomingProductToAdd != null) {
      val defaultSection = remember(incomingProductToAdd.barcode) {
        SupermarketSection.inferFromProduct(incomingProductToAdd).labelEs
      }
      val displayName =
        if (
          incomingProductToAdd.brand.isNotBlank() &&
            !incomingProductToAdd.name.contains(incomingProductToAdd.brand, ignoreCase = true)
        ) {
          "${incomingProductToAdd.name} (${incomingProductToAdd.brand})"
        } else {
          incomingProductToAdd.name
        }
      val rememberedPrice = remember(incomingProductToAdd.barcode, uiState.priceHistory) {
        shoppingViewModel.findRememberedPrice(displayName, incomingProductToAdd.barcode)?.lastPriceEur ?: 0.0
      }
      AddOrEditShoppingItemDialog(
        title = "Añadir producto a la lista",
        confirmLabel = "Añadir a lista",
        initialName = displayName,
        initialCategory = defaultSection,
        initialQuantity = 1L,
        initialUnitLabel = "ud",
        initialPriceEur = rememberedPrice,
        initialBarcode = incomingProductToAdd.barcode,
        priceHistory = uiState.priceHistory,
        onDismiss = onConsumedIncomingProduct,
        onConfirm = { name, category, quantity, unitLabel, priceEur ->
          shoppingViewModel.addItem(
            name = name,
            category = category,
            quantity = quantity,
            unitLabel = unitLabel,
            unitPriceEur = priceEur,
            barcode = incomingProductToAdd.barcode,
          )
          onConsumedIncomingProduct()
        },
      )
    }

    ShoppingListScreenContent(
      userDisplayName = user.displayName ?: user.email ?: "Mi cuenta",
      uiState = uiState,
      aiState = aiState,
      receiptState = receiptState,
      healthProfile = healthProfile,
      onSignOut = {
        scope.launch { signOutUser(context, auth) }
      },
      onSetStatusFilter = { shoppingViewModel.setStatusFilter(it) },
      onSetSectionFilter = { shoppingViewModel.setSectionFilter(it) },
      onAddItem = { name, category, qty, unit, price ->
        shoppingViewModel.addItem(name, category, qty, unit, price)
      },
      onTogglePurchased = { item, newChecked, price, qty ->
        shoppingViewModel.togglePurchased(item, newChecked, price, qty)
      },
      onUpdateItem = { id, name, category, qty, unit, price ->
        shoppingViewModel.updateItem(id, name, category, qty, unit, price)
      },
      onDeleteItem = { shoppingViewModel.deleteItem(it) },
      onClearPurchased = { shoppingViewModel.clearPurchasedItems() },
      onSaveBudget = { shoppingViewModel.updateBudget(it) },
      onGenerateAiList = { prompt -> shoppingViewModel.generateAiShoppingList(prompt, healthProfile) },
      onApplyAiSuggestions = { shoppingViewModel.applyAiSuggestions(it) },
      onResetAiSuggestion = { shoppingViewModel.resetAiSuggestion() },
      onAnalyzeReceiptUri = { uri -> shoppingViewModel.analyzeReceiptPhoto(context, uri) },
      onApplyReceiptItems = { items -> shoppingViewModel.applyReceiptItems(items) },
      onDismissReceipt = { shoppingViewModel.dismissReceiptReview() },
      onDeletePriceHistory = { id -> shoppingViewModel.deletePriceHistoryEntry(id) },
      modifier = modifier,
    )
  }
}

@Composable
private fun ShoppingAuthGateScreen(
  auth: FirebaseAuth,
  hasPendingProduct: Boolean,
  onAuthError: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(24.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.size(72.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.ShoppingCart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
          )
        }
      }

      Text(
        text = stringResource(R.string.shopping_auth_title),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
      )

      Text(
        text = stringResource(R.string.shopping_auth_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      if (hasPendingProduct) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Tienes un producto pendiente de añadir. Inicia sesión para guardarlo en tu lista.",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(14.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stringResource(R.string.shopping_price_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      GoogleSignInButton(
        auth = auth,
        onError = onAuthError,
      )
    }
  }
}

@Composable
private fun ShoppingListScreenContent(
  userDisplayName: String,
  uiState: ShoppingListUiState,
  aiState: AiListSuggestionUiState,
  receiptState: ReceiptScanUiState,
  healthProfile: HealthAlertProfile,
  onSignOut: () -> Unit,
  onSetStatusFilter: (ShoppingStatusFilter) -> Unit,
  onSetSectionFilter: (String?) -> Unit,
  onAddItem: (name: String, category: String, qty: Long, unit: String, price: Double) -> Unit,
  onTogglePurchased: (ShoppingItem, Boolean, Double, Long) -> Unit,
  onUpdateItem: (id: String, name: String, category: String, qty: Long, unit: String, price: Double) -> Unit,
  onDeleteItem: (String) -> Unit,
  onClearPurchased: () -> Unit,
  onSaveBudget: (Double) -> Unit,
  onGenerateAiList: (String) -> Unit,
  onApplyAiSuggestions: (List<com.example.domain.model.NewShoppingItemDraft>) -> Unit,
  onResetAiSuggestion: () -> Unit,
  onAnalyzeReceiptUri: (Uri) -> Unit,
  onApplyReceiptItems: (List<ReceiptLineItem>) -> Unit,
  onDismissReceipt: () -> Unit,
  onDeletePriceHistory: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showAddDialog by remember { mutableStateOf(false) }
  var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }
  var checkInTarget by remember { mutableStateOf<Pair<ShoppingItem, Boolean>?>(null) }
  var showBudgetDialog by remember { mutableStateOf(false) }
  var showAiSheet by remember { mutableStateOf(false) }
  var showPriceNote by remember { mutableStateOf(false) }
  var showReceiptSourceDialog by remember { mutableStateOf(false) }
  var showPriceHistorySheet by remember { mutableStateOf(false) }
  var pendingReceiptCameraUri by remember { mutableStateOf<Uri?>(null) }

  val takeReceiptLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val uri = pendingReceiptCameraUri
      if (success && uri != null) {
        onAnalyzeReceiptUri(uri)
      }
    }

  val receiptCameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        val uri = createTempReceiptPhotoUri(context)
        pendingReceiptCameraUri = uri
        takeReceiptLauncher.launch(uri)
      }
    }

  val pickReceiptLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onAnalyzeReceiptUri(uri)
      }
    }

  fun launchReceiptCamera() {
    val granted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    if (granted) {
      val uri = createTempReceiptPhotoUri(context)
      pendingReceiptCameraUri = uri
      takeReceiptLauncher.launch(uri)
    } else {
      receiptCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val sectionsInList = remember(uiState.items) {
    uiState.items.map { it.category }.distinct().sorted()
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxSize(),
  ) {
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.shopping_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = userDisplayName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { showBudgetDialog = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_budget_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Savings,
              contentDescription = stringResource(R.string.shopping_budget_label),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = { showPriceNote = !showPriceNote },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = "Información sobre precios",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onSignOut,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("sign_out_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.Logout,
              contentDescription = stringResource(R.string.shopping_sign_out),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item {
      LiveCartSummaryCard(
        uiState = uiState,
        onEditBudget = { showBudgetDialog = true },
      )
    }

    item {
      AnimatedVisibility(visible = showPriceNote) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.shopping_price_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }

    if (uiState.syncError != null) {
      item {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Aviso de sincronización: ${uiState.syncError}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = { showAddDialog = true },
            modifier = Modifier.weight(1f).height(48.dp).testTag("add_shopping_item_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.shopping_add_item), maxLines = 1)
          }
          FilledTonalButton(
            onClick = {
              onResetAiSuggestion()
              showAiSheet = true
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("ai_shopping_helper_button"),
          ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.shopping_ai_helper), maxLines = 1)
          }
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = { showReceiptSourceDialog = true },
            modifier = Modifier.weight(1f).height(44.dp).testTag("scan_receipt_button"),
          ) {
            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Ticket del súper", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = { showPriceHistorySheet = true },
            modifier = Modifier.weight(1f).height(44.dp).testTag("price_history_button"),
          ) {
            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Precios (${uiState.priceHistory.size})",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    item {
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        items(ShoppingStatusFilter.entries) { filter ->
          FilterChip(
            selected = uiState.statusFilter == filter,
            onClick = { onSetStatusFilter(filter) },
            label = {
              val suffix =
                when (filter) {
                  ShoppingStatusFilter.ALL -> " (${uiState.items.size})"
                  ShoppingStatusFilter.PENDING -> " (${uiState.pendingCount})"
                  ShoppingStatusFilter.IN_CART -> " (${uiState.purchasedCount})"
                }
              Text("${filter.labelEs}$suffix")
            },
          )
        }
        items(sectionsInList) { section ->
          FilterChip(
            selected = uiState.sectionFilter == section,
            onClick = { onSetSectionFilter(section) },
            label = { Text(section) },
          )
        }
      }
    }

    if (uiState.purchasedCount > 0) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "${uiState.purchasedCount} en el carrito · ${uiState.pendingCount} pendientes",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(
            onClick = onClearPurchased,
            modifier = Modifier.testTag("clear_purchased_button"),
          ) {
            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.shopping_clear_purchased))
          }
        }
      }
    }

    if (uiState.isLoading) {
      item {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
        ) {
          CircularProgressIndicator()
        }
      }
    } else if (uiState.filteredItems.isEmpty()) {
      item {
        ShoppingEmptyCard(
          hasAnyItems = uiState.items.isNotEmpty(),
          onAddManual = { showAddDialog = true },
          onOpenAi = {
            onResetAiSuggestion()
            showAiSheet = true
          },
        )
      }
    } else {
      items(uiState.filteredItems, key = { it.id }) { item ->
        ShoppingItemCard(
          item = item,
          onToggleCheck = {
            if (!item.purchased) {
              if (item.unitPriceEur <= 0.0) {
                checkInTarget = item to true
              } else {
                onTogglePurchased(item, true, item.unitPriceEur, item.quantity)
              }
            } else {
              onTogglePurchased(item, false, item.unitPriceEur, item.quantity)
            }
          },
          onEditPrice = { checkInTarget = item to false },
          onEditItem = { editingItem = item },
          onDeleteItem = { onDeleteItem(item.id) },
        )
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }

  if (showAddDialog) {
    AddOrEditShoppingItemDialog(
      title = "Añadir a la lista",
      confirmLabel = "Añadir",
      priceHistory = uiState.priceHistory,
      onDismiss = { showAddDialog = false },
      onConfirm = { name, category, qty, unit, price ->
        showAddDialog = false
        onAddItem(name, category, qty, unit, price)
      },
    )
  }

  val itemToEdit = editingItem
  if (itemToEdit != null) {
    AddOrEditShoppingItemDialog(
      title = "Editar artículo",
      confirmLabel = "Guardar",
      initialName = itemToEdit.name,
      initialCategory = itemToEdit.category,
      initialQuantity = itemToEdit.quantity,
      initialUnitLabel = itemToEdit.unitLabel,
      initialPriceEur = itemToEdit.unitPriceEur,
      initialBarcode = itemToEdit.barcode,
      priceHistory = uiState.priceHistory,
      onDismiss = { editingItem = null },
      onConfirm = { name, category, qty, unit, price ->
        editingItem = null
        onUpdateItem(itemToEdit.id, name, category, qty, unit, price)
      },
    )
  }

  val checkPair = checkInTarget
  if (checkPair != null) {
    CartCheckInPriceDialog(
      item = checkPair.first,
      markAsPurchasedOnSave = checkPair.second,
      onDismiss = { checkInTarget = null },
      onConfirm = { price, qty, purchased ->
        checkInTarget = null
        onTogglePurchased(checkPair.first, purchased, price, qty)
      },
    )
  }

  if (showBudgetDialog) {
    BudgetEditDialog(
      currentBudgetEur = uiState.budgetEur,
      onDismiss = { showBudgetDialog = false },
      onSaveBudget = { budget ->
        showBudgetDialog = false
        onSaveBudget(budget)
      },
    )
  }

  if (showAiSheet) {
    AiShoppingAssistantBottomSheet(
      aiState = aiState,
      healthProfile = healthProfile,
      onGenerate = onGenerateAiList,
      onApplySelected = { selected ->
        onApplyAiSuggestions(selected)
        showAiSheet = false
      },
      onDismiss = {
        showAiSheet = false
        onResetAiSuggestion()
      },
    )
  }

  if (showReceiptSourceDialog) {
    ReceiptSourceChooserDialog(
      onTakePhoto = { launchReceiptCamera() },
      onPickGallery = {
        pickReceiptLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onDismiss = { showReceiptSourceDialog = false },
    )
  }

  if (showPriceHistorySheet) {
    PriceHistoryBottomSheet(
      entries = uiState.priceHistory,
      onDeleteEntry = onDeletePriceHistory,
      onDismiss = { showPriceHistorySheet = false },
    )
  }

  when (receiptState) {
    ReceiptScanUiState.Idle -> Unit
    is ReceiptScanUiState.Loading -> {
      ReceiptLoadingDialog(onCancel = onDismissReceipt)
    }
    is ReceiptScanUiState.Review -> {
      ReceiptReviewDialog(
        result = receiptState.result,
        onApply = onApplyReceiptItems,
        onDismiss = onDismissReceipt,
      )
    }
    is ReceiptScanUiState.Error -> {
      AlertDialog(
        onDismissRequest = onDismissReceipt,
        title = { Text("No se pudo leer el ticket") },
        text = { Text(receiptState.message) },
        confirmButton = {
          Button(onClick = onDismissReceipt) { Text("Entendido") }
        },
      )
    }
  }
}

@Composable
private fun LiveCartSummaryCard(
  uiState: ShoppingListUiState,
  onEditBudget: () -> Unit,
) {
  val gradient =
    Brush.linearGradient(
      colors =
        listOf(
          MaterialTheme.colorScheme.primaryContainer,
          MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        )
    )

  Card(
    shape = MaterialTheme.shapes.extraLarge,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().testTag("live_cart_summary_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(gradient)
        .padding(18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Text(
            text = stringResource(R.string.shopping_cart_total_label).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = formatEur(uiState.cartTotalEur),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
          shape = RoundedCornerShape(14.dp),
        ) {
          Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Text(
              text = "${uiState.purchasedCount}/${uiState.items.size}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "en carrito",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(Modifier.height(12.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text(
              text = stringResource(R.string.shopping_pending_label),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = formatEur(uiState.pendingEstimatedEur),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text(
              text = stringResource(R.string.shopping_projected_label),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = formatEur(uiState.projectedTotalEur),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      if (uiState.budgetEur > 0.0) {
        Spacer(Modifier.height(12.dp))
        val ratio = (uiState.cartTotalEur / uiState.budgetEur).toFloat().coerceIn(0f, 1f)
        val remaining = uiState.budgetEur - uiState.cartTotalEur
        val isOver = remaining < 0.0
        val isNear = !isOver && ratio >= 0.85f
        val barColor =
          when {
            isOver -> QualityGradeE
            isNear -> QualityGradeC
            else -> MaterialTheme.colorScheme.primary
          }

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().clickable(onClick = onEditBudget),
        ) {
          Text(
            text = "Presupuesto: ${formatEur(uiState.budgetEur)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Surface(
            color =
              when {
                isOver -> QualityGradeEContainer
                isNear -> QualityGradeCContainer
                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
              },
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text =
                if (isOver) "Excedido ${formatEur(-remaining)}"
                else "Restan ${formatEur(remaining)}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color =
                when {
                  isOver -> QualityGradeE
                  isNear -> QualityGradeC
                  else -> MaterialTheme.colorScheme.primary
                },
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
          progress = { ratio },
          color = barColor,
          trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        )
      } else {
        Spacer(Modifier.height(8.dp))
        Text(
          text = "Pulsa aquí para fijar un presupuesto orientativo →",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.clickable(onClick = onEditBudget),
        )
      }
    }
  }
}

@Composable
private fun ShoppingItemCard(
  item: ShoppingItem,
  onToggleCheck: () -> Unit,
  onEditPrice: () -> Unit,
  onEditItem: () -> Unit,
  onDeleteItem: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (item.purchased) MaterialTheme.colorScheme.surfaceContainerLowest
          else MaterialTheme.colorScheme.surfaceContainerLow,
      ),
    border =
      BorderStroke(
        1.dp,
        if (item.purchased) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        else MaterialTheme.colorScheme.outlineVariant,
      ),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
    ) {
      Checkbox(
        checked = item.purchased,
        onCheckedChange = { onToggleCheck() },
        modifier = Modifier.minimumInteractiveComponentSize().testTag("item_checkbox_${item.id}"),
      )

      Column(
        modifier = Modifier
          .weight(1f)
          .clickable(onClick = onEditItem)
          .padding(vertical = 2.dp),
      ) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleSmall,
          textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None,
          color =
            if (item.purchased) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "${item.quantity} ${item.unitLabel}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "· ${item.category}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.width(6.dp))

      Surface(
        onClick = onEditPrice,
        color =
          if (item.unitPriceEur > 0.0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("item_price_${item.id}"),
      ) {
        Column(
          horizontalAlignment = Alignment.End,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          if (item.unitPriceEur > 0.0) {
            Text(
              text = formatEur(item.lineTotalEur),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            if (item.quantity > 1L) {
              Text(
                text = "${formatEur(item.unitPriceEur)}/${item.unitLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            Text(
              text = "Poner €",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      IconButton(
        onClick = onEditItem,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Edit,
          contentDescription = "Editar artículo",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }

      IconButton(
        onClick = onDeleteItem,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.DeleteOutline,
          contentDescription = "Eliminar artículo",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun ShoppingEmptyCard(
  hasAnyItems: Boolean,
  onAddManual: () -> Unit,
  onOpenAi: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(24.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.ShoppingBag,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text =
          if (hasAnyItems) "No hay artículos con este filtro"
          else "Tu lista de la compra está vacía",
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
      )
      Text(
        text =
          if (hasAnyItems) "Prueba a cambiar el filtro o añadir otro producto."
          else "Añade productos manualmente, desde el escáner o pídele al asistente IA que prepare tu compra según tu perfil de salud.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (!hasAnyItems) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = onAddManual,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Text("Añadir manual")
          }
          Button(
            onClick = onOpenAi,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Text("Pedir a la IA")
          }
        }
      }
    }
  }
}
