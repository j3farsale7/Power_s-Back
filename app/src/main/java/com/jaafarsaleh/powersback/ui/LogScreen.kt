package com.jaafarsaleh.powersback.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.core.Monitor
import com.jaafarsaleh.powersback.core.Stage
import com.jaafarsaleh.powersback.data.Outage
import com.jaafarsaleh.powersback.data.OutageLog
import com.jaafarsaleh.powersback.ui.theme.LampAmber
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class MonthTotal(val label: String, val count: Int, val totalMs: Long)

@Composable
fun LogScreen(onBack: () -> Unit) {
    val res = LocalResources.current
    val entries by OutageLog.entries.collectAsStateWithLifecycle()
    val status by Monitor.status.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000)
        }
    }

    val months = remember(entries) { monthlyTotals(entries) }
    val dateFmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    Scaffold(
        topBar = {
            BackTopBar(stringResource(R.string.log_title), onBack) {
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) { Text(stringResource(R.string.log_clear)) }
                }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val ongoing = status.outageStart.takeIf {
                it > 0 && (status.stage == Stage.ARMED || status.stage == Stage.CONFIRMING)
            }
            if (ongoing != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.log_ongoing), color = LampAmber, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(
                                    R.string.log_ongoing_since,
                                    dateFmt.format(Date(ongoing)),
                                    res.durationLabel(now - ongoing),
                                )
                            )
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.log_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 32.dp),
                    )
                }
                return@LazyColumn
            }

            item { SectionTitle(stringResource(R.string.log_monthly)) }
            items(months) { m ->
                Card {
                    Column(Modifier.padding(16.dp)) {
                        Text(m.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(
                                R.string.log_month_summary,
                                res.durationLabel(m.totalMs),
                                pluralStringResource(R.plurals.outages, m.count, m.count),
                            ),
                            color = LampAmber,
                        )
                        Text(
                            stringResource(R.string.log_month_average, res.durationLabel(m.totalMs / m.count)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.log_satire),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            item { SectionTitle(stringResource(R.string.log_all)) }
            items(entries) { o ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(dateFmt.format(Date(o.start)), modifier = Modifier.weight(1f))
                    Text(res.durationLabel(o.durationMs), color = LampAmber, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider()
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.log_clear_title)) },
            text = { Text(stringResource(R.string.log_clear_text)) },
            confirmButton = {
                TextButton(onClick = {
                    OutageLog.clear()
                    confirmClear = false
                }) { Text(stringResource(R.string.log_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

private fun monthlyTotals(entries: List<Outage>): List<MonthTotal> {
    val fmt = SimpleDateFormat("LLLL yyyy", Locale.getDefault())
    val cal = Calendar.getInstance()
    return entries
        .groupBy {
            cal.timeInMillis = it.start
            cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
        }
        .entries
        .sortedByDescending { it.key }
        .map { (_, list) ->
            MonthTotal(fmt.format(Date(list.first().start)), list.size, list.sumOf { it.durationMs })
        }
}
