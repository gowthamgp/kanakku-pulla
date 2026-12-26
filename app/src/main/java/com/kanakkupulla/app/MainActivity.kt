package com.kanakkupulla.app

import android.os.Bundle
import android.app.DatePickerDialog
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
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

private val indianBanks = listOf("State Bank of India", "HDFC Bank", "ICICI Bank", "Axis Bank", "Kotak Mahindra Bank", "Bank of Baroda", "Punjab National Bank", "Canara Bank", "Union Bank of India", "Indian Bank", "Bank of India", "Central Bank of India", "Indian Overseas Bank", "UCO Bank", "IDBI Bank", "YES Bank", "IndusInd Bank", "Federal Bank", "South Indian Bank", "Karnataka Bank", "Tamilnad Mercantile Bank", "City Union Bank", "Karur Vysya Bank", "RBL Bank", "Bandhan Bank", "AU Small Finance Bank", "Ujjivan Small Finance Bank", "Equitas Small Finance Bank", "DBS Bank India", "Other / Custom")
private fun formatIndianAmount(raw: String): String {
    val clean = raw.replace(",", "").filter { it.isDigit() || it == '.' }
    if (clean.isBlank()) return ""
    val p = clean.split(".", limit = 2)
    val w = p[0].ifBlank { "0" }
    val g = if (w.length <= 3) w else w.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + w.takeLast(3)
    return if (p.size > 1) g + "." + p[1].take(2) else g
}
private enum class SortMode { MATURITY, AMOUNT_HIGH, AMOUNT_LOW, RATE_HIGH, BANK }
private enum class AppTab { DASHBOARD, DEPOSITS, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KanakkuPullaApp(vm: FdViewModel) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("kanakku_pulla_settings", android.content.Context.MODE_PRIVATE) }
    val deposits by vm.deposits.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showAdd by remember { mutableStateOf(false) }
    var groupByBank by remember { mutableStateOf(true) }
    var sortMode by remember { mutableStateOf(SortMode.MATURITY) }
    var fontScale by remember { mutableFloatStateOf(preferences.getFloat("font_scale", 1.0f)) }
    val money = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val activeDeposits = deposits.filter { it.status == "Active" }
    val total = activeDeposits.sumOf { it.principalAmount }
    val monthly = activeDeposits.sumOf { it.estimatedMonthlyInterest }
    val sorted = when (sortMode) {
        SortMode.MATURITY -> deposits.sortedBy { it.maturityDate }
        SortMode.AMOUNT_HIGH -> deposits.sortedByDescending { it.principalAmount }
        SortMode.AMOUNT_LOW -> deposits.sortedBy { it.principalAmount }
        SortMode.RATE_HIGH -> deposits.sortedByDescending { it.annualRate }
        SortMode.BANK -> deposits.sortedBy { it.bankName.lowercase() }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF205642))) {
        val currentDensity = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, fontScale)) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text("Kanakku Pulla", fontWeight = FontWeight.Bold)
                                Text("கணக்கு புள்ள", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(
                            selected = selectedTab == AppTab.DASHBOARD,
                            onClick = { selectedTab = AppTab.DASHBOARD },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Dashboard") },
                            label = { Text("Dashboard") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == AppTab.DEPOSITS,
                            onClick = { selectedTab = AppTab.DEPOSITS },
                            icon = { Icon(Icons.Default.AccountBalance, contentDescription = "My FDs") },
                            label = { Text("My FDs") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == AppTab.SETTINGS,
                            onClick = { selectedTab = AppTab.SETTINGS },
                            icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                            label = { Text("Settings") }
                        )
                    }
                },
                floatingActionButton = {
                    if (selectedTab == AppTab.DEPOSITS) {
                        ExtendedFloatingActionButton(
                            onClick = { showAdd = true },
                            icon = { Icon(Icons.Default.Add, contentDescription = null) },
                            text = { Text("Add FD", fontWeight = FontWeight.Bold) },
                            containerColor = androidx.compose.ui.graphics.Color(0xFFFFC857),
                            contentColor = androidx.compose.ui.graphics.Color(0xFF173F2E),
                            elevation = FloatingActionButtonDefaults.elevation(
                                defaultElevation = 8.dp,
                                pressedElevation = 12.dp
                            )
                        )
                    }
                }
            ) { padding ->
                when (selectedTab) {
                    AppTab.DASHBOARD -> DashboardScreen(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        total = money.format(total),
                        monthly = money.format(monthly),
                        activeCount = activeDeposits.size,
                        maturityCount = activeDeposits.count { it.maturityDate.isNotBlank() },
                        pendingForms = activeDeposits.count { it.form121Status.equals("Pending", true) },
                        money = money,
                        deposits = activeDeposits.sortedBy { it.maturityDate }.take(3),
                        onViewDeposits = { selectedTab = AppTab.DEPOSITS }
                    )
                    AppTab.DEPOSITS -> DepositsScreen(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        deposits = deposits,
                        sorted = sorted,
                        groupByBank = groupByBank,
                        onGroupChange = { groupByBank = it },
                        sortMode = sortMode,
                        onSortChange = { sortMode = it },
                        money = money
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        fontScale = fontScale,
                        onFontScaleChange = {
                            fontScale = it
                            preferences.edit().putFloat("font_scale", it).apply()
                        }
                    )
                }
            }
            if (showAdd) AddFdDialog(
                onDismiss = { showAdd = false },
                onSave = { vm.add(it); showAdd = false }
            )
        }
    }
}

@Composable
private fun DashboardScreen(
    modifier: Modifier,
    total: String,
    monthly: String,
    activeCount: Int,
    maturityCount: Int,
    pendingForms: Int,
    money: NumberFormat,
    deposits: List<FixedDeposit>,
    onViewDeposits: () -> Unit
) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Your FD overview", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Total FD investment", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f))
                Text(total, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Estimated monthly interest", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f))
                Text(monthly, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("Active FDs", activeCount.toString(), Modifier.weight(1f))
            SummaryTile("Form 121 pending", pendingForms.toString(), Modifier.weight(1f))
        }
        Text("Upcoming maturities", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (deposits.isEmpty()) {
            Text("No fixed deposits added yet. Open My FDs to add your first deposit.")
        } else {
            deposits.forEach { fd ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(fd.bankName, fontWeight = FontWeight.Bold)
                        Text(money.format(fd.principalAmount), style = MaterialTheme.typography.titleMedium)
                        Text("Maturity: ${fd.maturityDate}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        OutlinedButton(onClick = onViewDeposits, modifier = Modifier.fillMaxWidth()) {
            Text("View all fixed deposits")
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepositsScreen(
    modifier: Modifier,
    deposits: List<FixedDeposit>,
    sorted: List<FixedDeposit>,
    groupByBank: Boolean,
    onGroupChange: (Boolean) -> Unit,
    sortMode: SortMode,
    onSortChange: (SortMode) -> Unit,
    money: NumberFormat
) {
    var expandedSort by remember { mutableStateOf(false) }
    Column(modifier.padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("My Fixed Deposits", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Group by bank",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            Switch(checked = groupByBank, onCheckedChange = onGroupChange)
        }
        Box {
            OutlinedButton(onClick = { expandedSort = true }) {
                Text("Sort: " + when (sortMode) {
                    SortMode.MATURITY -> "Maturity"
                    SortMode.AMOUNT_HIGH -> "Amount ↓"
                    SortMode.AMOUNT_LOW -> "Amount ↑"
                    SortMode.RATE_HIGH -> "Interest rate ↓"
                    SortMode.BANK -> "Bank A–Z"
                })
            }
            DropdownMenu(expanded = expandedSort, onDismissRequest = { expandedSort = false }) {
                listOf(
                    "Maturity date" to SortMode.MATURITY,
                    "Amount: high to low" to SortMode.AMOUNT_HIGH,
                    "Amount: low to high" to SortMode.AMOUNT_LOW,
                    "Interest rate: high to low" to SortMode.RATE_HIGH,
                    "Bank name A–Z" to SortMode.BANK
                ).forEach { (label, mode) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { onSortChange(mode); expandedSort = false })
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

@Composable
private fun SettingsScreen(modifier: Modifier, fontScale: Float, onFontScaleChange: (Float) -> Unit) {
    Column(
        modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings & Accessibility", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Text size", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${(fontScale * 100).toInt()}%")
                Slider(value = fontScale, onValueChange = onFontScaleChange, valueRange = 0.9f..1.6f)
                Text("The selected text size is applied throughout the app and saved on this phone.")
                Text("Preview: Kanakku Pulla", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Storage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Your fixed deposit records are stored locally on this device.")
            }
        }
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
    var bank by remember { mutableStateOf("State Bank of India") }
    var customBank by remember { mutableStateOf("") }
    var bankMenu by remember { mutableStateOf(false) }
    var branch by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("") }
    var maturity by remember { mutableStateOf("") }
    var tenureYears by remember { mutableStateOf("1") }
    var tenureMonths by remember { mutableStateOf("0") }
    var frequency by remember { mutableStateOf("Monthly") }
    var form by remember { mutableStateOf("Pending") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add fixed deposit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).imePadding()) {
                Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = bankMenu, onExpandedChange = { bankMenu = !bankMenu }) {
                        OutlinedTextField(bank, {}, readOnly = true, label = { Text("Select bank *") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(bankMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = bankMenu, onDismissRequest = { bankMenu = false }) {
                            indianBanks.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { bank = option; bankMenu = false }) }
                        }
                    }
                    if (bank == "Other / Custom") OutlinedTextField(customBank, { customBank = it }, label = { Text("Enter custom bank name *") }, singleLine = true)
                    OutlinedTextField(branch, { branch = it }, label = { Text("Branch") }, singleLine = true)
                    OutlinedTextField(reference, { reference = it }, label = { Text("FD reference number") }, singleLine = true)
                    OutlinedTextField(amount, { amount = formatIndianAmount(it) }, label = { Text("Deposit amount (₹) *") }, supportingText = { Text("Indian format, e.g. 12,50,000") }, singleLine = true)
                    OutlinedTextField(rate, { rate = it }, label = { Text("Annual interest rate (%) *") }, singleLine = true)
                    DateField("Opening date *", opening, { opening = it })
                    Text("Maturity period", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(tenureYears, { tenureYears = it.filter(Char::isDigit).take(2) }, label = { Text("Years") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(tenureMonths, { tenureMonths = it.filter(Char::isDigit).take(2) }, label = { Text("Months") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    val calculatedMaturity = remember(opening, tenureYears, tenureMonths) {
                        runCatching {
                            java.time.LocalDate.parse(opening)
                                .plusYears(tenureYears.toLongOrNull() ?: 0L)
                                .plusMonths(tenureMonths.toLongOrNull() ?: 0L).toString()
                        }.getOrNull().orEmpty()
                    }
                    if (calculatedMaturity.isNotBlank()) {
                        Text("Calculated maturity date: $calculatedMaturity", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("Choose the opening date and enter the deposit period to calculate maturity.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Interest payout frequency", style = MaterialTheme.typography.labelLarge)
                    var menu by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = !menu }) {
                        OutlinedTextField(frequency, {}, readOnly = true, label = { Text("Payout frequency") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            listOf("Monthly", "Quarterly", "Half-yearly", "Yearly", "On Maturity").forEach { option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = { frequency = option; menu = false })
                            }
                        }
                    }
                    var formMenu by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = formMenu, onExpandedChange = { formMenu = !formMenu }) {
                        OutlinedTextField(form, {}, readOnly = true, label = { Text("Form 121 status") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(formMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = formMenu, onDismissRequest = { formMenu = false }) {
                            listOf("Pending", "Submitted", "Not applicable").forEach { option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = { form = option; formMenu = false })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = (if (bank == "Other / Custom") customBank.isNotBlank() else bank.isNotBlank()) && (amount.replace(",", "").toDoubleOrNull() ?: 0.0) > 0 &&
                    (rate.toDoubleOrNull() ?: -1.0) >= 0 && opening.isNotBlank() && (tenureYears.toIntOrNull() ?: 0) + (tenureMonths.toIntOrNull() ?: 0) > 0 && runCatching { java.time.LocalDate.parse(opening) }.isSuccess,
                onClick = {
                    onSave(FixedDeposit(
                        bankName = (if (bank == "Other / Custom") customBank else bank).trim(),
                        branchName = branch.trim(),
                        referenceNumber = reference.trim(),
                        principalAmount = amount.replace(",", "").toDouble(),
                        annualRate = rate.toDouble(),
                        openingDate = opening.trim(),
                        maturityDate = java.time.LocalDate.parse(opening).plusYears(tenureYears.toLongOrNull() ?: 0L).plusMonths(tenureMonths.toLongOrNull() ?: 0L).toString(),
                        payoutFrequency = frequency,
                        form121Status = form
                    ))
                }
            ) { Text("Save FD") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DateField(label: String, value: String, onValueChange: (String) -> Unit) {
    val context = LocalContext.current
    val openPicker = {
        val calendar = java.util.Calendar.getInstance()
        val parts = value.split("-")
        if (parts.size == 3) runCatching {
            calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                onValueChange(String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month + 1, day))
            },
            calendar.get(java.util.Calendar.YEAR),
            calendar.get(java.util.Calendar.MONTH),
            calendar.get(java.util.Calendar.DAY_OF_MONTH)
        ).show()
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                value = value,
                onValueChange = {},
                readOnly = true,
                label = { Text(label) },
                placeholder = { Text("DD MMM YYYY") },
                modifier = Modifier.fillMaxWidth()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable { openPicker() }
            )
        }
        IconButton(onClick = { openPicker() }) {
            Icon(Icons.Default.DateRange, contentDescription = "Choose $label")
        }
    }
}
