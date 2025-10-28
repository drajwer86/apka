package com.example.car_maintenance.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.car_maintenance.data.SettingsManager
import com.example.car_maintenance.data.model.ActivityComplete
import com.example.car_maintenance.data.model.Car
import com.example.car_maintenance.utils.CurrencyUtils
import com.example.car_maintenance.utils.UnitUtils
import com.example.car_maintenance.viewmodel.MainViewModel
import com.example.car_maintenance.data.model.ActivityType
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.LocalCarWash
import com.example.car_maintenance.ui.components.ActivityTypeIcon
import com.example.car_maintenance.utils.DateUtils
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToAddActivity: () -> Unit,
    onNavigateToActivityDetail: (Long) -> Unit,
    onNavigateToCars: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val selectedCar by viewModel.selectedCar.collectAsState()
    val activities by viewModel.activities.collectAsState()
    val cars by viewModel.cars.collectAsState()
    
    // Add sorting state
    var sortByMileage by remember { mutableStateOf(false) }
    var sortAscending by remember { mutableStateOf(false) }
    
    // Sort activities based on selected option
    val sortedActivities = remember(activities, sortByMileage, sortAscending) {
        val sorted = if (sortByMileage) {
            if (sortAscending) {
                activities.sortedBy { it.activity.mileage }
            } else {
                activities.sortedByDescending { it.activity.mileage }
            }
        } else {
            if (sortAscending) {
                activities.sortedBy { it.activity.date }
            } else {
                activities.sortedByDescending { it.activity.date }
            }
        }
        sorted
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Car Maintenance") },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToAddActivity,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Activity")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Car selector
            if (cars.isNotEmpty()) {
                CarSelector(
                    cars = cars,
                    selectedCar = selectedCar,
                    onCarSelected = { viewModel.selectCar(it.id) },
                    onManageCars = onNavigateToCars
                )
            }
            
            // Quick stats
            selectedCar?.let { car ->
                QuickStatsCard(
                    viewModel = viewModel,
                    onNavigateToReports = onNavigateToReports,
                    onNavigateToReminders = onNavigateToReminders
                )
            }
            
            // Sort options
Card(
    modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp)
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Sort by selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sort by:",
                style = MaterialTheme.typography.titleSmall
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !sortByMileage,
                    onClick = { sortByMileage = false },
                    label = { Text("Date") },
                    leadingIcon = if (!sortByMileage) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null
                )
                
                FilterChip(
                    selected = sortByMileage,
                    onClick = { sortByMileage = true },
                    label = { Text("Mileage") },
                    leadingIcon = if (sortByMileage) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null
                )
            }
        }
        
        // Order selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Order:",
                style = MaterialTheme.typography.titleSmall
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !sortAscending,
                    onClick = { sortAscending = false },
                    label = { 
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (sortByMileage) Icons.Default.ArrowDownward else Icons.Default.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(if (sortByMileage) "High to Low" else "Newest First")
                        }
                    }
                )
                
                FilterChip(
                    selected = sortAscending,
                    onClick = { sortAscending = true },
                    label = { 
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (sortByMileage) Icons.Default.ArrowUpward else Icons.Default.ArrowUpward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(if (sortByMileage) "Low to High" else "Oldest First")
                        }
                    }
                )
            }
        }
    }
}
            
            // Activities list
            if (sortedActivities.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Build,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "No activities yet",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "Tap + to add your first maintenance record",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sortedActivities) { activityComplete ->
                        ActivityCard(
                            activityComplete = activityComplete,
                            onClick = { onNavigateToActivityDetail(activityComplete.activity.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CarSelector(
    cars: List<Car>,
    selectedCar: Car?,
    onCarSelected: (Car) -> Unit,
    onManageCars: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.DirectionsCar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = selectedCar?.let { "${it.brand} ${it.model}" } ?: "Select a car",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    selectedCar?.let {
                        Text(
                            text = "${it.year}",
                            style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant
                         )
                    }
                }
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onManageCars) {
                    Icon(Icons.Default.Settings, contentDescription = "Manage cars")
                }
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null
                )
            }
        }
        
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            cars.forEach { car ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = "${car.brand} ${car.model}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                 text = "${car.year}",
                                 style = MaterialTheme.typography.bodySmall,
                                 color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        onCarSelected(car)
                        expanded = false
                    },
                    leadingIcon = {
                        if (car.id == selectedCar?.id) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun QuickStatsCard(
    viewModel: MainViewModel,
    onNavigateToReports: () -> Unit,
    onNavigateToReminders: () -> Unit
) {
    val totalCost by viewModel.totalCost.collectAsState()
    val costPerKm by viewModel.costPerKm.collectAsState()
    val fuelEfficiency by viewModel.fuelEfficiency.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val settingsManager = SettingsManager(LocalContext.current)
    val currency by settingsManager.currency.collectAsState(initial = "USD")
    val distanceUnit by settingsManager.distanceUnit.collectAsState(initial = UnitUtils.DistanceUnit.KILOMETERS)
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick Stats",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (reminders.isNotEmpty()) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.error
                        ) {
                            Text("${reminders.size}")
                        }
                    }
                    
                    TextButton(onClick = onNavigateToReports) {
                        Text("View All")
                    }
                }
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem(
                    icon = Icons.Default.AttachMoney,
                    label = "Total Cost",
                    value = CurrencyUtils.getCurrencyByCode(currency).symbol + String.format("%.2f", totalCost)
                )
                
                StatItem(
                    icon = Icons.Default.Speed,
                    label = "Cost/km",
                    value = CurrencyUtils.getCurrencyByCode(currency).symbol + String.format("%.2f", costPerKm)
                )
                
                fuelEfficiency?.let {
                    StatItem(
                        icon = Icons.Default.LocalGasStation,
                        label = if (distanceUnit == UnitUtils.DistanceUnit.KILOMETERS) "L/100km" else "MPG",
                        value = String.format("%.1f", it)
                    )
                }
            }
            
            if (reminders.isNotEmpty()) {
                Divider()
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateToReminders)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "${reminders.size} active reminder${if (reminders.size > 1) "s" else ""}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    
                    Icon(
                        Icons.Default.KeyboardArrowRight,
                        contentDescription = null
                    )
                }
            }
        }
    }
}

@Composable
fun StatItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ActivityCard(
    activityComplete: ActivityComplete,
    onClick: () -> Unit
) {
    val activity = activityComplete.activity
    val settingsManager = SettingsManager(LocalContext.current)
    val currency by settingsManager.currency.collectAsState(initial = "USD")
    val distanceUnit by settingsManager.distanceUnit.collectAsState(initial = UnitUtils.DistanceUnit.KILOMETERS)
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left side: Icon and activity info
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Activity type icon
                ActivityTypeIcon(
                    activityType = activity.type,
                    size = 40.dp
                )
                
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Activity Type with Picture Icon
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activity.type.getDisplayName(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        
                        // Pictures count - MOVED HERE
                        if (activityComplete.images.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = activityComplete.images.size.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    
                    // Date and Mileage in one row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Date
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = com.example.car_maintenance.utils.DateUtils.formatDate(activity.date),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        
                        // Mileage
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val unit = if (distanceUnit == UnitUtils.DistanceUnit.KILOMETERS) "km" else "mi"
                            Text(
                                text = "${activity.mileage.toInt()} $unit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            
            // Right side: Cost
            val currencySymbol = CurrencyUtils.getCurrencyByCode(currency).symbol
            val formattedCost = String.format("%.2f", activity.cost)
            Text(
                text = "$currencySymbol$formattedCost",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}