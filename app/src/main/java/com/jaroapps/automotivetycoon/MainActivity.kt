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
import com.jaroapps.automotivetycoon.sim.DirectorAppointment
import com.jaroapps.automotivetycoon.sim.DirectorArchetype
import com.jaroapps.automotivetycoon.sim.SimulationEngine
import com.jaroapps.automotivetycoon.sim.MarketResearchLevel
import com.jaroapps.automotivetycoon.sim.MarketSegment
import com.jaroapps.automotivetycoon.sim.SimulationResult
import com.jaroapps.automotivetycoon.sim.QuarterSnapshot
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
    var companyCount by remember { mutableFloatStateOf(10f) }
    var marketSizeThousands by remember { mutableFloatStateOf(100f) }
    var volatility by remember { mutableFloatStateOf(0.25f) }
    var entryProbability by remember { mutableFloatStateOf(0.30f) }
    var blackSwanProbability by remember { mutableFloatStateOf(0.30f) }
    var researchLevel by remember { mutableStateOf(MarketResearchLevel.ADVANCED) }
    var researchMenuExpanded by remember { mutableStateOf(false) }
    var playerCapital by remember { mutableFloatStateOf(250f) }
    var seedText by remember { mutableStateOf("42") }
    var strategy by remember { mutableStateOf(StrategyProfile.MASS_MARKET) }
    var strategyMenuExpanded by remember { mutableStateOf(false) }
    var director by remember { mutableStateOf(DirectorArchetype.BALANCED) }
    var directorMenuExpanded by remember { mutableStateOf(false) }
    var directorChangeEnabled by remember { mutableStateOf(false) }
    var directorChangeYearText by remember { mutableStateOf("5") }
    var directorChangeQuarter by remember { mutableStateOf(1) }
    var directorChangeQuarterMenuExpanded by remember { mutableStateOf(false) }
    var replacementDirector by remember { mutableStateOf(DirectorArchetype.TURNAROUND_SPECIALIST) }
    var replacementDirectorMenuExpanded by remember { mutableStateOf(false) }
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
                        range = 6f..20f,
                        steps = 13,
                        onValueChange = { companyCount = it }
                    )
                    ParameterSlider(
                        title = "Размер рынка за квартал",
                        valueLabel = "${marketSizeThousands.toInt()} тыс. покупателей",
                        value = marketSizeThousands,
                        range = 10f..300f,
                        steps = 28,
                        onValueChange = { marketSizeThousands = it }
                    )
                    ParameterSlider(
                        title = "Стартовый капитал игрока",
                        valueLabel = "${playerCapital.toInt()} млн",
                        value = playerCapital,
                        range = 50f..500f,
                        steps = 44,
                        onValueChange = { playerCapital = it }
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
                    ParameterSlider(
                        title = "Вероятность крупного события за год",
                        valueLabel = "${(blackSwanProbability * 100).toInt()}%",
                        value = blackSwanProbability,
                        range = 0f..0.8f,
                        steps = 7,
                        onValueChange = { blackSwanProbability = it }
                    )

                    Box {
                        OutlinedButton(
                            onClick = { researchMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Исследование рынка: ${researchLevel.title}")
                        }
                        DropdownMenu(
                            expanded = researchMenuExpanded,
                            onDismissRequest = { researchMenuExpanded = false }
                        ) {
                            MarketResearchLevel.values().forEach { option ->
                                DropdownMenuItem(
                                    text = { Text("${option.title} · точность ${(option.forecastAccuracy * 100).toInt()}%") },
                                    onClick = {
                                        researchLevel = option
                                        researchMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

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

                    Box {
                        OutlinedButton(
                            onClick = { directorMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Директор компании: ${director.title}")
                        }
                        DropdownMenu(
                            expanded = directorMenuExpanded,
                            onDismissRequest = { directorMenuExpanded = false }
                        ) {
                            DirectorArchetype.values().forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.title) },
                                    onClick = {
                                        director = option
                                        directorMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Card {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Смена директора по ходу симуляции", fontWeight = FontWeight.SemiBold)
                            OutlinedButton(
                                onClick = { directorChangeEnabled = !directorChangeEnabled },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (directorChangeEnabled) "Отключить запланированную смену"
                                    else "Запланировать смену директора"
                                )
                            }
                            if (directorChangeEnabled) {
                                OutlinedTextField(
                                    value = directorChangeYearText,
                                    onValueChange = { input ->
                                        directorChangeYearText = input.filter { it.isDigit() }
                                    },
                                    label = { Text("Год назначения") },
                                    supportingText = {
                                        Text("От 1 до ${years.toInt()} лет симуляции.")
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Box {
                                    OutlinedButton(
                                        onClick = { directorChangeQuarterMenuExpanded = true },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Квартал назначения: $directorChangeQuarter")
                                    }
                                    DropdownMenu(
                                        expanded = directorChangeQuarterMenuExpanded,
                                        onDismissRequest = {
                                            directorChangeQuarterMenuExpanded = false
                                        }
                                    ) {
                                        (1..4).forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text("Квартал $option") },
                                                onClick = {
                                                    directorChangeQuarter = option
                                                    directorChangeQuarterMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                Box {
                                    OutlinedButton(
                                        onClick = { replacementDirectorMenuExpanded = true },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Новый директор: ${replacementDirector.title}")
                                    }
                                    DropdownMenu(
                                        expanded = replacementDirectorMenuExpanded,
                                        onDismissRequest = {
                                            replacementDirectorMenuExpanded = false
                                        }
                                    ) {
                                        DirectorArchetype.values().forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option.title) },
                                                onClick = {
                                                    replacementDirector = option
                                                    replacementDirectorMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "Новый руководитель начнёт влиять на прогноз, цены, производство, расходы и обновление модели с начала выбранного квартала. История предыдущих периодов не изменится.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                        demandVolatility = volatility.toDouble(),
                                        annualEntryProbability = entryProbability.toDouble(),
                                        randomSeed = seed,
                                        playerStrategy = strategy,
                                        playerDirector = director,
                                        playerDirectorAppointments = if (directorChangeEnabled) {
                                            listOf(
                                                DirectorAppointment(
                                                    year = directorChangeYearText.toIntOrNull()
                                                        ?: throw IllegalArgumentException(
                                                            "Укажите корректный год смены директора."
                                                        ),
                                                    quarter = directorChangeQuarter,
                                                    archetype = replacementDirector
                                                )
                                            )
                                        } else {
                                            emptyList()
                                        },
                                        playerResearchLevel = researchLevel,
                                        blackSwanProbabilityPerYear = blackSwanProbability.toDouble(),
                                        startingPlayerCash = playerCapital.toDouble() * 1_000_000.0,
                                        baseQuarterlyDemand = marketSizeThousands.toInt() * 1_000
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
    val playerForecastError = result.history.mapNotNull { snapshot ->
        snapshot.companies.firstOrNull { it.isPlayer }?.let { company ->
            company.actualDemand.takeIf { it > 0 }?.let {
                kotlin.math.abs(company.forecastDemand - company.actualDemand).toDouble() / it
            }
        }
    }.average().takeIf { it.isFinite() } ?: 0.0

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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("Ошибка прогноза", "${(playerForecastError * 100).toInt()}%", Modifier.weight(1f))
            MetricCard("Запасы отрасли", formatUnits(lastQuarter?.industryInventory ?: 0L), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard(
                "Обновления модели",
                (player?.modelRefreshCount ?: 0).toString(),
                Modifier.weight(1f)
            )
            MetricCard(
                "Опыт сегмента",
                "${String.format(Locale.US, "%.1f", player?.specializationExperienceYears ?: 0.0)} лет",
                Modifier.weight(1f)
            )
        }
        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Директор компании", fontWeight = FontWeight.SemiBold)
                Text(
                    player?.directorArchetype?.title ?: "—",
                    fontWeight = FontWeight.Medium
                )
                val traits = player?.directorTraits
                DirectorTraitLine("Рыночное чутьё", traits?.marketInsight ?: 0.0)
                DirectorTraitLine("Операционная дисциплина", traits?.operationalDiscipline ?: 0.0)
                DirectorTraitLine("Финансовая дисциплина", traits?.financialDiscipline ?: 0.0)
                DirectorTraitLine("Адаптивность", traits?.adaptability ?: 0.0)
                DirectorTraitLine("Продуктовое видение", traits?.productVision ?: 0.0)
                DirectorTraitLine("Склонность к риску", traits?.riskTolerance ?: 0.0)
                DirectorTraitLine("Коммерческие навыки", traits?.commercialSkill ?: 0.0)
            }
        }
        val directorChanges = result.history.mapNotNull { snapshot ->
            snapshot.playerDirectorChange?.let { snapshot to it }
        }
        if (directorChanges.isNotEmpty()) {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("История смены директора", fontWeight = FontWeight.SemiBold)
                    directorChanges.forEach { (period, change) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Год ${period.year}, квартал ${period.quarter}", fontSize = 12.sp)
                            Text(
                                "${change.previousArchetype.title} → ${change.newArchetype.title}",
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Состояние бренда", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(
                        "Известность",
                        "${((player?.brandAwareness ?: 0.0) * 100).toInt()}%",
                        Modifier.weight(1f)
                    )
                    MetricCard(
                        "Репутация",
                        "${((player?.brandReputation ?: 0.0) * 100).toInt()}%",
                        Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(
                        "Удовлетворённость",
                        "${((player?.brandSatisfaction ?: 0.0) * 100).toInt()}%",
                        Modifier.weight(1f)
                    )
                    MetricCard(
                        "Лояльность · ${player?.focus?.title ?: "—"}",
                        "${((player?.brandLoyalty ?: 0.0) * 100).toInt()}%",
                        Modifier.weight(1f)
                    )
                }
                Text("Лояльность по сегментам", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                MarketSegment.values().forEach { segment ->
                    val loyalty = player?.brandLoyaltyBySegment?.get(segment) ?: 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(segment.title, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        Text(
                            "${(loyalty * 100).toInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        lastQuarter?.let { MarketEconomySection(it) }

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
                Text("Денежные средства: игрок и отрасль", fontWeight = FontWeight.SemiBold)
                FinanceChart(result)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)))
                        Spacer(Modifier.width(6.dp))
                        Text("Компания игрока", fontSize = 11.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(50)))
                        Spacer(Modifier.width(6.dp))
                        Text("Все активные компании", fontSize = 11.sp)
                    }
                }
                Text(
                    "Баланс денежных средств, млн $ · это не оценка активов и не чистая прибыль.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        MarketEventsSection(result)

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
private fun MarketEconomySection(snapshot: QuarterSnapshot) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Покупатели и бюджеты рынка", fontWeight = FontWeight.SemiBold)
            Text(
                "Потенциальные покупатели: ${formatUnits(snapshot.totalPotentialBuyers.toLong())} · " +
                    "готовы покупать по текущим ценам: ${formatUnits(snapshot.totalDemand.toLong())}",
                fontSize = 13.sp
            )
            Text(
                "Совокупный бюджет потенциальных покупателей: ${formatMoney(snapshot.totalPurchaseBudget)}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                "Цикл числа покупателей: ${(snapshot.marketSizeIndex * 100).toInt()}% · " +
                    "индекс бюджета на человека: ${(snapshot.purchasingPowerIndex * 100).toInt()}%",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Индекс внешних издержек: ${(snapshot.inputCostIndex * 100).toInt()}% · " +
                    "долгосрочный сдвиг предпочтений: ${(snapshot.segmentTrendCycleIndex * 100).toInt()}%",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            snapshot.segments.forEach { segment ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            segment.segment.title,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                        Text(
                            "${(segment.affordabilityIndex * 100).toInt()}% доступности",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "${formatUnits(segment.potentialBuyers.toLong())} потенциальных → " +
                            "${formatUnits(segment.demand.toLong())} покупателей · бюджет " +
                            "${formatMoney(segment.averageBuyerBudget)} на человека " +
                            "(${formatMoney(segment.totalPurchaseBudget)} всего)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectorTraitLine(title: String, value: Double) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f), fontSize = 12.sp)
        Text(
            "${(value * 100).toInt()}%",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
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
private fun FinanceChart(result: SimulationResult) {
    val playerValues = result.history.map { (it.playerCash / 1_000_000.0).toFloat() }
    val industryValues = result.history.map { (it.industryCash / 1_000_000.0).toFloat() }
    val chartColor = MaterialTheme.colorScheme.primary
    val industryColor = MaterialTheme.colorScheme.tertiary

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        if (playerValues.size < 2) return@Canvas
        val allValues = playerValues + industryValues
        val minimum = (allValues.minOrNull() ?: 0f).let { if (it > 0f) 0f else it }
        val maximum = (allValues.maxOrNull() ?: 1f).coerceAtLeast(minimum + 1f)
        fun makePath(values: List<Float>): Path {
            val points = values.mapIndexed { index, value ->
                val x = size.width * index / (values.size - 1).toFloat()
                val y = size.height - ((value - minimum) / (maximum - minimum)) * size.height
                Offset(x, y)
            }
            return Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
        }
        drawPath(makePath(industryValues), color = industryColor, style = Stroke(width = 3.dp.toPx()))
        drawPath(makePath(playerValues), color = chartColor, style = Stroke(width = 3.dp.toPx()))
    }
}

@Composable
private fun MarketEventsSection(result: SimulationResult) {
    val eventEntries = result.history.mapIndexedNotNull { index, snapshot ->
        val event = snapshot.marketEvent ?: return@mapIndexedNotNull null
        val previousType = result.history.getOrNull(index - 1)?.marketEvent?.type
        event.takeIf { previousType != it.type }
    }.takeLast(6)

    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Крупные рыночные события", fontWeight = FontWeight.SemiBold)
            Text(
                "За симуляцию: ${result.totalMarketEvents}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (eventEntries.isEmpty()) {
                Text("За этот период крупных событий не произошло.")
            } else {
                eventEntries.forEach { event ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            event.type.title,
                            fontWeight = FontWeight.Medium,
                            color = if (event.type.isPositive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error
                        )
                        Text(
                            event.type.description,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Сила: ${(event.severity * 100).toInt()}% · осталось кварталов: ${event.remainingQuarters}",
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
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
