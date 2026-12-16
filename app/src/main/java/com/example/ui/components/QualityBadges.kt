package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.EcoScoreGrade
import com.example.domain.model.NovaGroup
import com.example.domain.model.NutriScoreGrade
import com.example.domain.model.NutrientLevel
import com.example.domain.model.QualityTier
import com.example.ui.theme.QualityGradeA
import com.example.ui.theme.QualityGradeAContainer
import com.example.ui.theme.QualityGradeB
import com.example.ui.theme.QualityGradeBContainer
import com.example.ui.theme.QualityGradeC
import com.example.ui.theme.QualityGradeCContainer
import com.example.ui.theme.QualityGradeCInk
import com.example.ui.theme.QualityGradeD
import com.example.ui.theme.QualityGradeDContainer
import com.example.ui.theme.QualityGradeE
import com.example.ui.theme.QualityGradeEContainer
import com.example.ui.theme.QualityUnknown
import com.example.ui.theme.QualityUnknownContainer
import java.util.Locale

fun nutriScoreColor(grade: NutriScoreGrade): Pair<Color, Color> =
  when (grade) {
    NutriScoreGrade.A -> QualityGradeA to QualityGradeAContainer
    NutriScoreGrade.B -> QualityGradeB to QualityGradeBContainer
    NutriScoreGrade.C -> QualityGradeCInk to QualityGradeCContainer
    NutriScoreGrade.D -> QualityGradeD to QualityGradeDContainer
    NutriScoreGrade.E -> QualityGradeE to QualityGradeEContainer
    NutriScoreGrade.UNKNOWN -> QualityUnknown to QualityUnknownContainer
  }

fun novaColor(nova: NovaGroup): Pair<Color, Color> =
  when (nova) {
    NovaGroup.NOVA_1 -> QualityGradeA to QualityGradeAContainer
    NovaGroup.NOVA_2 -> QualityGradeB to QualityGradeBContainer
    NovaGroup.NOVA_3 -> QualityGradeCInk to QualityGradeCContainer
    NovaGroup.NOVA_4 -> QualityGradeE to QualityGradeEContainer
    NovaGroup.UNKNOWN -> QualityUnknown to QualityUnknownContainer
  }

fun tierColor(tier: QualityTier): Pair<Color, Color> =
  when (tier) {
    QualityTier.EXCELLENT -> QualityGradeA to QualityGradeAContainer
    QualityTier.GOOD -> QualityGradeB to QualityGradeBContainer
    QualityTier.MODERATE -> QualityGradeCInk to QualityGradeCContainer
    QualityTier.POOR -> QualityGradeE to QualityGradeEContainer
  }

fun nutrientLevelColor(level: NutrientLevel): Pair<Color, Color> =
  when (level) {
    NutrientLevel.LOW -> QualityGradeA to QualityGradeAContainer
    NutrientLevel.MODERATE -> QualityGradeCInk to QualityGradeCContainer
    NutrientLevel.HIGH -> QualityGradeE to QualityGradeEContainer
    NutrientLevel.UNKNOWN -> QualityUnknown to QualityUnknownContainer
  }

@Composable
fun NutriScoreBadge(
  grade: NutriScoreGrade,
  modifier: Modifier = Modifier,
) {
  val (fg, bg) = nutriScoreColor(grade)
  Surface(
    color = bg,
    shape = RoundedCornerShape(10.dp),
    modifier = modifier.border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Text(
        text = "NUTRI",
        style = MaterialTheme.typography.labelSmall,
        color = fg.copy(alpha = 0.85f),
      )
      Spacer(Modifier.width(4.dp))
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(20.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(fg),
      ) {
        Text(
          text = grade.code,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
      }
    }
  }
}

@Composable
fun NovaBadge(
  nova: NovaGroup,
  modifier: Modifier = Modifier,
) {
  val (fg, bg) = novaColor(nova)
  Surface(
    color = bg,
    shape = RoundedCornerShape(10.dp),
    modifier = modifier.border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(fg),
      )
      Spacer(Modifier.width(5.dp))
      Text(
        text = nova.badgeLabel,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = fg,
      )
    }
  }
}

@Composable
fun EcoScoreBadge(
  eco: EcoScoreGrade,
  modifier: Modifier = Modifier,
) {
  val (fg, bg) =
    when (eco) {
      EcoScoreGrade.A -> QualityGradeA to QualityGradeAContainer
      EcoScoreGrade.B -> QualityGradeB to QualityGradeBContainer
      EcoScoreGrade.C -> QualityGradeCInk to QualityGradeCContainer
      EcoScoreGrade.D -> QualityGradeD to QualityGradeDContainer
      EcoScoreGrade.E -> QualityGradeE to QualityGradeEContainer
      EcoScoreGrade.UNKNOWN -> QualityUnknown to QualityUnknownContainer
    }
  Surface(
    color = bg,
    shape = RoundedCornerShape(10.dp),
    modifier = modifier.border(1.dp, fg.copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
  ) {
    Text(
      text = if (eco == EcoScoreGrade.UNKNOWN) "ECO ?" else "ECO ${eco.code}",
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = fg,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun QualityScorePill(
  score: Int,
  tier: QualityTier,
  modifier: Modifier = Modifier,
) {
  val (fg, bg) = tierColor(tier)
  Surface(
    color = bg,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier.border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Text(
        text = "$score/100",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = fg,
      )
      Text(
        text = tier.labelEs,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
      )
    }
  }
}

@Composable
fun NutrientTrafficRow(
  label: String,
  level: NutrientLevel,
  gramsPer100g: Double?,
  modifier: Modifier = Modifier,
) {
  val (fg, bg) = nutrientLevelColor(level)
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (gramsPer100g != null) {
          Text(
            text = "${String.format(Locale.forLanguageTag("es-ES"), "%.1f", gramsPer100g)} g / 100 g",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .clip(CircleShape)
              .background(fg),
          )
          Spacer(Modifier.width(5.dp))
          Text(
            text = level.labelEs,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
          )
        }
      }
    }
  }
}
