package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HealthAlertProfile
import com.example.data.local.HealthProfilesState
import com.example.domain.logic.AlertSeverity
import com.example.domain.logic.HealthAlert
import com.example.ui.theme.CharcoalInk
import com.example.ui.theme.QualityGradeC
import com.example.ui.theme.QualityGradeCContainer
import com.example.ui.theme.QualityGradeCInk
import com.example.ui.theme.QualityGradeE
import com.example.ui.theme.QualityGradeEContainer

@Composable
fun HealthProfileIconButton(
  activeCount: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  tint: Color = MaterialTheme.colorScheme.onSurface,
  isFamilyMode: Boolean = false,
) {
  IconButton(
    onClick = onClick,
    modifier = modifier.minimumInteractiveComponentSize().testTag("health_profile_button"),
  ) {
    BadgedBox(
      badge = {
        if (activeCount > 0 || isFamilyMode) {
          Badge(
            containerColor =
              if (isFamilyMode) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.secondary,
          ) {
            Text(if (isFamilyMode) "Fam" else "$activeCount")
          }
        }
      },
    ) {
      Icon(
        imageVector = if (isFamilyMode) Icons.Filled.Groups else Icons.Outlined.HealthAndSafety,
        contentDescription = stringResource(R.string.alerts_profile_button),
        tint = tint,
      )
    }
  }
}

@Composable
fun HealthAlertPopUpDialog(
  productName: String,
  alerts: List<HealthAlert>,
  onDismiss: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val hasCritical = alerts.any { it.severity == AlertSeverity.CRITICAL }
  val accentColor = if (hasCritical) QualityGradeE else QualityGradeC
  val dialogAccent = if (hasCritical) MaterialTheme.colorScheme.error else QualityGradeC

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Surface(
        color = if (hasCritical) QualityGradeEContainer else QualityGradeCContainer,
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(
          imageVector =
            if (hasCritical) Icons.Filled.ReportProblem else Icons.Outlined.WarningAmber,
          contentDescription = null,
          tint = if (hasCritical) QualityGradeE else QualityGradeCInk,
          modifier = Modifier.padding(10.dp).size(28.dp),
        )
      }
    },
    title = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = stringResource(R.string.alert_popup_title),
          style = MaterialTheme.typography.headlineSmall,
          color = dialogAccent,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = productName,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        alerts.forEach { alert ->
          HealthAlertRowCard(alert = alert)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = accentColor,
            contentColor = Color.White,
          ),
        modifier = Modifier.testTag("alert_popup_confirm"),
      ) {
        Text(stringResource(R.string.alert_popup_dismiss))
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          onDismiss()
          onOpenSettings()
        },
        modifier = Modifier.testTag("alert_popup_configure"),
      ) {
        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.alert_popup_configure))
      }
    },
  )
}

@Composable
fun HealthAlertRowCard(
  alert: HealthAlert,
  modifier: Modifier = Modifier,
) {
  val isCritical = alert.severity == AlertSeverity.CRITICAL
  val badgeFg = if (isCritical) QualityGradeE else QualityGradeCInk
  val fg = if (isCritical) QualityGradeE else QualityGradeC
  val bg = if (isCritical) QualityGradeEContainer else QualityGradeCContainer

  Surface(
    color = bg,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      modifier = Modifier.padding(12.dp),
    ) {
      Icon(
        imageVector =
          if (isCritical) Icons.Filled.NotificationsActive else Icons.Outlined.WarningAmber,
        contentDescription = null,
        tint = badgeFg,
        modifier = Modifier.padding(top = 2.dp).size(20.dp),
      )
      Spacer(Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Surface(
          color = badgeFg,
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = alert.category.audienceLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
        Spacer(Modifier.height(5.dp))
        Text(
          text = alert.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = CharcoalInk,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = alert.detail,
          style = MaterialTheme.typography.bodySmall,
          color = CharcoalInk.copy(alpha = 0.85f),
        )
      }
    }
  }
}

@Composable
fun HealthAlertsSection(
  alerts: List<HealthAlert>,
  modifier: Modifier = Modifier,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Text(
      text = stringResource(R.string.alerts_section_title),
      style = MaterialTheme.typography.titleMedium,
    )
    if (alerts.isEmpty()) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(12.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.VerifiedUser,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.alerts_none_detected),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    } else {
      alerts.forEach { alert ->
        HealthAlertRowCard(alert = alert)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HealthProfileBottomSheet(
  profilesState: HealthProfilesState,
  onSelectProfile: (String) -> Unit,
  onToggleFamilyMode: (Boolean) -> Unit,
  onAddProfile: (String) -> Unit,
  onDeleteProfile: (String) -> Unit,
  onUpdateProfile: ((HealthAlertProfile) -> HealthAlertProfile) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val selected = profilesState.selectedProfile
  val profile = selected.profile
  var showAddInput by remember { mutableStateOf(false) }
  var newProfileName by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.HealthAndSafety,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
          text = stringResource(R.string.alerts_profile_title),
          style = MaterialTheme.typography.headlineSmall,
        )
      }
      Spacer(Modifier.height(6.dp))
      Text(
        text = stringResource(R.string.alerts_profile_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(14.dp))

      // Family mode switch (combines all profiles)
      Surface(
        color =
          if (profilesState.familyModeEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
          else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        border =
          BorderStroke(
            1.dp,
            if (profilesState.familyModeEnabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant,
          ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Groups,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
              Text(
                text = "Modo compra familiar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Combina a la vez las alertas de todos los perfiles guardados (${profilesState.profiles.size}).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Switch(
            checked = profilesState.familyModeEnabled,
            onCheckedChange = onToggleFamilyMode,
            modifier = Modifier.testTag("toggle_family_mode"),
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      // Multi-profile chips
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Perfiles (${profilesState.profiles.size})",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (profilesState.profiles.size > 1) {
          TextButton(
            onClick = { onDeleteProfile(selected.id) },
            modifier = Modifier.testTag("delete_profile_button"),
          ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Eliminar \"${selected.name}\"")
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        profilesState.profiles.forEach { named ->
          val isSelected = named.id == selected.id
          FilterChip(
            selected = isSelected,
            onClick = { onSelectProfile(named.id) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text("${named.name} (${named.profile.activeCount})") },
          )
        }
        FilterChip(
          selected = showAddInput,
          onClick = { showAddInput = !showAddInput },
          leadingIcon = {
            Icon(
              imageVector = if (showAddInput) Icons.Filled.Close else Icons.Filled.Add,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = { Text("Nuevo perfil") },
          modifier = Modifier.testTag("new_profile_chip"),
        )
      }

      if (showAddInput) {
        Spacer(Modifier.height(10.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedTextField(
            value = newProfileName,
            onValueChange = { newProfileName = it.take(28) },
            label = { Text("Nombre (ej. Hijo celíaco)") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("new_profile_name_input"),
          )
          Button(
            onClick = {
              if (newProfileName.isNotBlank()) {
                onAddProfile(newProfileName)
                newProfileName = ""
                showAddInput = false
              }
            },
            enabled = newProfileName.isNotBlank(),
            modifier = Modifier.height(52.dp).testTag("new_profile_save_button"),
          ) {
            Text("Crear")
          }
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

      Text(
        text = "Editando alertas de: ${selected.name}",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 10.dp),
      )

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileToggleRow(
          title = "Alimentos poco saludables",
          subtitle = "Ultraprocesados (NOVA 4), Nutri-Score D/E y aditivos críticos",
          checked = profile.alertUnhealthyQuality,
          onCheckedChange = { v -> onUpdateProfile { it.copy(alertUnhealthyQuality = v) } },
          testTag = "toggle_alert_unhealthy",
        )
        ProfileToggleRow(
          title = "Celíacos (Gluten)",
          subtitle = "Avisa si contiene trigo, cebada, centeno, avena o trazas de gluten",
          checked = profile.alertCeliacGluten,
          onCheckedChange = { v -> onUpdateProfile { it.copy(alertCeliacGluten = v) } },
          testTag = "toggle_alert_celiac",
        )
        ProfileToggleRow(
          title = "Diabéticos (Azúcares)",
          subtitle = "Avisa ante niveles altos de azúcar o jarabes añadidos",
          checked = profile.alertDiabetesSugar,
          onCheckedChange = { v -> onUpdateProfile { it.copy(alertDiabetesSugar = v) } },
          testTag = "toggle_alert_diabetes",
        )
        ProfileToggleRow(
          title = "Hipertensos (Sal / Sodio)",
          subtitle = "Avisa si supera los umbrales recomendados de sal por 100 g",
          checked = profile.alertHypertensionSalt,
          onCheckedChange = { v -> onUpdateProfile { it.copy(alertHypertensionSalt = v) } },
          testTag = "toggle_alert_hypertension",
        )
        ProfileToggleRow(
          title = "Intolerancia a la lactosa",
          subtitle = "Detecta leche, lactosa, suero lácteo o derivados",
          checked = profile.alertLactose,
          onCheckedChange = { v -> onUpdateProfile { it.copy(alertLactose = v) } },
          testTag = "toggle_alert_lactose",
        )
        ProfileToggleRow(
          title = "Alergia a frutos secos",
          subtitle = "Detecta almendras, avellanas, nueces, cacahuetes y trazas",
          checked = profile.alertNuts,
          onCheckedChange = { v -> onUpdateProfile { it.copy(alertNuts = v) } },
          testTag = "toggle_alert_nuts",
        )
      }

      Spacer(Modifier.height(18.dp))
      Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text(stringResource(R.string.close))
      }
    }
  }
}

@Composable
private fun ProfileToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.testTag(testTag),
      )
    }
  }
}
