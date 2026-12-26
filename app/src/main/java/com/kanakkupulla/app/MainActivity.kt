package com.kanakkupulla.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kanakkupulla.app.data.AppDatabase
import com.kanakkupulla.app.data.FixedDeposit
import com.kanakkupulla.app.data.FixedDepositDao
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AppDatabase.get(this).fixedDepositDao()
        setContent {
            val vm: FdViewModel = viewModel(factory = FdViewModel.factory(dao))
            KanakkuPullaApp(vm)
        }
    }
}

class FdViewModel(private val dao: FixedDepositDao) : ViewModel() {
    val deposits = dao.observeDeposits().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun add(item: FixedDeposit) = viewModelScope.launch { dao.insert(item) }
    companion object {
        fun factory(dao: FixedDepositDao) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = FdViewModel(dao) as T
        }
    }
}

private enum class SortMode { MATURITY, AMOUNT_HIGH, AMOUNT_LOW, RATE_HIGH, BANK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KanakkuPullaApp(vm: FdViewModel) {
    val deposits by vm.deposits.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var groupByBank by remember { mutableStateOf(true) }
    var sortMode by remember { mutableStateOf(SortMode.MATURITY) }
    var fontScale by remember { mutableFloatStateOf(1f) }
    val money = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val total = deposits.filter { it.status == "Active" }.sumOf { it.principalAmount }
    val monthly = deposits.filter { it.status == "Active" }.sumOf { it.estimatedMonthlyInterest }
    val sorted = when (sortMode) {
        SortMode.MATURITY -> deposits.sortedBy { it.maturityDate }
        SortMode.AMOUNT_HIGH -> deposits.sortedByDescending { it.principalAmount }
        SortMode.AMOUNT_LOW -> deposits.sortedBy { it.principalAmount }
        SortMode.RATE_HIGH -> deposits.sortedByDescending { it.annualRate }
        SortMode.BANK -> deposits.sortedBy { it.bankName.lowercase() }
    }
    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF205642))) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Column { Text("Kanakku Pulla", fontWeight = FontWeight.Bold); Text("கணக்கு புள்ள", style = MaterialTheme.typography.labelMedium) } },
                    actions = { IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings") } }
                )
            },
            floatingActionButton = { FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, "Add fixed deposit") } }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Total FD investment", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f))
                        Text(money.format(total), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Text("Estimated monthly interest", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f))
                        Text(money.format(monthly), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("My Fixed Deposits", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Group by bank", style = MaterialTheme.typography.labelMedium)
                        Switch(checked = groupByBank, onCheckedChange = { groupByBank = it })
                    }
                }
                var expandedSort by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { expandedSort = true }) { Text("Sort: ${when(sortMode){SortMode.MATURITY->"Maturity";SortMode.AMOUNT_HIGH->"Amount ↓";SortMode.AMOUNT_LOW->"Amount ↑";SortMode.RATE_HIGH->"Interest rate ↓";SortMode.BANK->"Bank A–Z"}}") }
                    DropdownMenu(expanded = expandedSort, onDismissRequest = { expandedSort = false }) {
                        listOf("Maturity date" to SortMode.MATURITY, "Amount: high to low" to SortMode.AMOUNT_HIGH, "Amount: low to high" to SortMode.AMOUNT_LOW, "Interest rate: high to low" to SortMode.RATE_HIGH, "Bank name A–Z" to SortMode.BANK).forEach { (label, mode) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { sortMode = mode; expandedSort = false })
                        }
                    }
                }
                if (deposits.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No fixed deposits added yet", style = MaterialTheme.typography.titleMedium)
                            Text("Tap + to add the first FD", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else if (groupByBank) {
                    LazyColumn(contentPadding = PaddingValues(bottom = 90.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val grouped = sorted.groupBy { it.bankName }
                        grouped.forEach { (bank, itemsForBank) ->
                            item(key = bank) {
                                var expanded by remember(bank) { mutableStateOf(true) }
                                val bankTotal = itemsForBank.sumOf { it.principalAmount }
                                val bankMonthly = itemsForBank.sumOf { it.estimatedMonthlyInterest }
                                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(bank, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                                Text("${itemsForBank.size} deposit(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(money.format(bankTotal), fontWeight = FontWeight.Bold)
                                            IconButton(onClick = { expanded = !expanded }) { Text(if (expanded) "−" else "+") }
                                        }
                                        Text("Monthly interest equivalent: ${money.format(bankMonthly)}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                                        if (expanded) itemsForBank.forEach { fd -> FdRow(fd, money) }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 90.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sorted, key = { it.id }) { FdRow(it, money) }
                    }
                }
            }
        }
        if (showAdd) AddFdDialog(onDismiss = { showAdd = false }, onSave = { vm.add(it); showAdd = false })
        if (showSettings) AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Display settings") },
            text = { Column {
                Text("Text size: ${(fontScale * 100).toInt()}%")
                Slider(value = fontScale, onValueChange = { fontScale = it }, valueRange = .9f..1.5f)
                Text("The full app-wide font preference will be persisted in a later step.")
            } },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun FdRow(fd: FixedDeposit, money: NumberFormat) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f))) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(money.format(fd.principalAmount), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("${fd.annualRate}% p.a.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
            Text("Maturity: ${fd.maturityDate}  •  ${fd.payoutFrequency}", style = MaterialTheme.typography.bodySmall)
            Text("Monthly equivalent: ${money.format(fd.estimatedMonthlyInterest)}  •  Form 121: ${fd.form121Status}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFdDialog(onDismiss: () -> Unit, onSave: (FixedDeposit) -> Unit) {
    var bank by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("") }
    var maturity by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("Monthly") }
    var form by remember { mutableStateOf("Pending") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add fixed deposit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 520.dp)) {
                androidx.compose.foundation.rememberScrollState().let { scroll ->
                    Column(Modifier.fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(bank, { bank = it }, label = { Text("Bank name *") }, singleLine = true)
                        OutlinedTextField(branch, { branch = it }, label = { Text("Branch") }, singleLine = true)
                        OutlinedTextField(reference, { reference = it }, label = { Text("FD reference number") }, singleLine = true)
                        OutlinedTextField(amount, { amount = it }, label = { Text("Deposit amount (₹) *") }, singleLine = true)
                        OutlinedTextField(rate, { rate = it }, label = { Text("Annual interest rate (%) *") }, singleLine = true)
                        OutlinedTextField(opening, { opening = it }, label = { Text("Opening date (YYYY-MM-DD)") }, singleLine = true)
                        OutlinedTextField(maturity, { maturity = it }, label = { Text("Maturity date (YYYY-MM-DD) *") }, singleLine = true)
                        Text("Interest payout frequency", style = MaterialTheme.typography.labelLarge)
                        var menu by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = !menu }) {
                            OutlinedTextField(frequency, {}, readOnly = true, label = { Text("Payout frequency") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                listOf("Monthly", "Quarterly", "Half-yearly", "Yearly", "On Maturity").forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { frequency = option; menu = false }) }
                            }
                        }
                        var formMenu by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = formMenu, onExpandedChange = { formMenu = !formMenu }) {
                            OutlinedTextField(form, {}, readOnly = true, label = { Text("Form 121 status") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(formMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = formMenu, onDismissRequest = { formMenu = false }) {
                                listOf("Pending", "Submitted", "Not applicable").forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { form = option; formMenu = false }) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = bank.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0 && (rate.toDoubleOrNull() ?: -1.0) >= 0 && maturity.isNotBlank(), onClick = {
                onSave(FixedDeposit(bankName = bank.trim(), branchName = branch.trim(), referenceNumber = reference.trim(), principalAmount = amount.toDouble(), annualRate = rate.toDouble(), openingDate = opening.trim(), maturityDate = maturity.trim(), payoutFrequency = frequency, form121Status = form))
            }) { Text("Save FD") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
