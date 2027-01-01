package com.jaroapps.automotivetycoon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaroapps.automotivetycoon.sim.SimulationConfig
import com.jaroapps.automotivetycoon.sim.SimulationEngine
import com.jaroapps.automotivetycoon.sim.SimulationResult
import com.jaroapps.automotivetycoon.sim.StrategyProfile
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                SimulationLabScreen()
            }
        }
    }
}

@Composable
private fun SimulationLabScreen() {
    var years by remember { mutableFloatStateOf(30f) }
    var companyCount by remember { mutableFloatStateOf(6f) }
    var volatility by remember { mutableFloatStateOf(0.15f) }
    var entryProbability by remember { mutableFloatStateOf(0.30f) }
    var seedText by remember { mutableStateOf("42") }
    var strategy by remember { mutableStateOf(StrategyProfile.MASS_MARKET) }
    var strategyMenuExpanded by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SimulationResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "AUTOMOTIVE TYCOON",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Text("Simulation Lab", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Исследовательская панель экономики. Меняйте параметры и запускайте повторяемые эксперименты.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Параметры эксперимента", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)

                    ParameterSlider(
                        title = "Продолжительность",
                        valueLabel = "${years.toInt()} лет · ${years.toInt() * 4} кварталов",
                        value = years,
                        range = 5f..100f,
                        steps = 18,
                        onValueChange = { years = it }
                    )
                    ParameterSlider(
                        title = "Стартовые компании",
                        valueLabel = companyCount.toInt().toString(),
                        value = companyCount,
                        range = 2f..15f,
                        steps = 12,
                        onValueChange = { companyCount = it }
                    )
                    ParameterSlider(
                        title = "Волатильность спроса",
                        valueLabel = "${(volatility * 100).toInt()}%",
                        value = volatility,
                        range = 0f..0.5f,
                        steps = 9,
                        onValueChange = { volatility = it }
                    )
                    ParameterSlider(
                        title = "Вероятность входа новой компании за год",
                        valueLabel = "${(entryProbability * 100).toInt()}%",
                        value = entryProbability,
                        range = 0f..1f,
                        steps = 9,
                        onValueChange = { entryProbability = it }
                    )

                    Box {
                        OutlinedButton(
                            onClick = { strategyMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Стратегия компании игрока: ${strategy.title}")
                        }
                        DropdownMenu(
                            expanded = strategyMenuExpanded,
                            onDismissRequest = { strategyMenuExpanded = false }
                        ) {
                            StrategyProfile.values().forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.title) },
                                    onClick = {
                                        strategy = option
                                        strategyMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = seedText,
                        onValueChange = { input -> seedText = input.filter { it.isDigit() || it == '-' } },
                        label = { Text("Random seed") },
                        supportingText = { Text("Одинаковые параметры и seed должны давать одинаковый результат.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val seed = seedText.toLongOrNull() ?: 42L
                            error = null
                            result = runCatching {
                                SimulationEngine().run(
                                    SimulationConfig(
                                        years = years.toInt(),
                                        startingCompanies = companyCount.toInt(),
                                        demandVolatility = volatility,
                                        annualEntryProbability = entryProbability,
                                        randomSeed = seed,
                                        playerStrategy = strategy
                                    )
                                )
                            }.onFailure { error = it.message ?: "Не удалось выполнить симуляцию" }.getOrNull()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Запустить симуляцию")
                    }
                    Text(
                        "Примечание: это ранний прототип с упрощёнными формулами, а не окончательный баланс игры.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            error?.let { message ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(message, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }

            result?.let { simulation ->
                ResultsSection(simulation)
            } ?: EmptyResultsHint()
        }
    }
}

@Composable
private fun ParameterSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(valueLabel, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps
        )
    }
}

@Composable
private fun ResultsSection(result: SimulationResult) {
    val player = result.playerFinal
    val lastQuarter = result.history.lastOrNull()
    val activeCount = lastQuarter?.activeCompanyCount ?: 0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Результаты", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("Компании", activeCount.toString(), Modifier.weight(1f))
            MetricCard("Новые", result.totalEntrants.toString(), Modifier.weight(1f))
            MetricCard("Банкротства", result.totalBankruptcies.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("Деньги игрока", formatMoney(player?.cash ?: 0.0), Modifier.weight(1f))
            MetricCard("Продано", formatUnits(player?.cumulativeUnitsSold ?: 0L), Modifier.weight(1f))
        }

        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Изменение числа компаний", fontWeight = FontWeight.SemiBold)
                CompanyCountChart(result)
                Text(
                    "По кварталам · seed ${result.config.randomSeed}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Финальный рейтинг компаний", fontWeight = FontWeight.SemiBold)
                result.finalCompanies.take(10).forEachIndexed { index, company ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${index + 1}.", modifier = Modifier.width(28.dp), color = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                company.name + if (company.isPlayer) " · игрок" else "",
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "${company.focus.title} · " + if (company.isActive) "действует" else "ушла с рынка",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(formatMoney(company.cash), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Text(
            "Экономические коэффициенты пока предварительные. Для выводов о балансе сравнивайте несколько seed и сценариев.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
    }
}

@Composable
private fun CompanyCountChart(result: SimulationResult) {
    val values = result.history.map { it.activeCompanyCount.toFloat() }
    val chartColor = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        if (values.size < 2) return@Canvas
        val minValue = (values.minOrNull() ?: 0f).coerceAtMost(0f)
        val maxValue = (values.maxOrNull() ?: 1f).coerceAtLeast(minValue + 1f)
        val points = values.mapIndexed { index, value ->
            val x = size.width * index / (values.size - 1).toFloat()
            val y = size.height - ((value - minValue) / (maxValue - minValue)) * size.height
            Offset(x, y)
        }
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, color = chartColor, style = Stroke(width = 3.dp.toPx()))
        points.forEach { point -> drawCircle(chartColor, radius = 3.dp.toPx(), center = point) }
    }
}

@Composable
private fun EmptyResultsHint() {
    Card {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("↗", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Результаты появятся здесь", fontWeight = FontWeight.SemiBold)
                Text(
                    "Настройте параметры выше и нажмите «Запустить симуляцию».",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatMoney(value: Double): String {
    val prefix = "$"
    return when {
        kotlin.math.abs(value) >= 1_000_000_000.0 ->
            prefix + String.format(Locale.US, "%.2fB", value / 1_000_000_000.0)
        kotlin.math.abs(value) >= 1_000_000.0 ->
            prefix + String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        else -> prefix + String.format(Locale.US, "%,.0f", value)
    }
}

private fun formatUnits(value: Long): String = String.format(Locale.US, "%,d", value)
