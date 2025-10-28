package com.example.car_maintenance.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.car_maintenance.data.model.ActivityType
import com.example.car_maintenance.ui.components.ActivityTypeIcon
import com.example.car_maintenance.utils.CurrencyUtils
import com.example.car_maintenance.utils.DateUtils
import com.example.car_maintenance.utils.UnitUtils
import com.example.car_maintenance.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.io.File
import android.widget.Toast
import androidx.compose.material.icons.filled.Download
import coil.request.ImageRequest
import coil.size.Size
import coil.size.Precision
import android.provider.MediaStore
import android.os.Environment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityDetailScreen(
    viewModel: MainViewModel,
    activityId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    val activityComplete by viewModel.repository.getCompleteActivityById(activityId)
        .collectAsState(initial = null)
    val currency by viewModel.settingsManager.currency.collectAsState(initial = "USD")
    val distanceUnit by viewModel.settingsManager.distanceUnit.collectAsState(
        initial = UnitUtils.DistanceUnit.KILOMETERS
    )
    val volumeUnit by viewModel.settingsManager.volumeUnit.collectAsState(
        initial = UnitUtils.VolumeUnit.LITERS
    )
    
    var showDeleteDialog by remember { mutableStateOf(false) }
    var selectedImageIndex by remember { mutableStateOf<Int?>(null) }
    var showDeleteImageDialog by remember { mutableStateOf(false) }
    
    activityComplete?.let { complete ->
        val activity = complete.activity
        val refuelingDetails = complete.refuelingDetails
        
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Activity Details") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = onNavigateToEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Activity Type Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ActivityTypeIcon(
                            activityType = activity.type,
                            size = 56.dp
                        )
                        
                        Column {
                            Text(
                                text = activity.type.getDisplayName(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = DateUtils.formatDate(activity.date),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                
                // Main Details Card
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Divider()
                        
                        // Mileage
                        DetailRow(
                            icon = Icons.Default.Speed,
                            label = "Mileage",
                            value = "${activity.mileage.toInt()} ${if (distanceUnit == UnitUtils.DistanceUnit.KILOMETERS) "km" else "mi"}"
                        )
                        
                        // Cost
                        DetailRow(
                            icon = Icons.Default.AttachMoney,
                            label = "Cost",
                            value = CurrencyUtils.getCurrencyByCode(currency).symbol + String.format("%.2f", activity.cost)
                        )
                        
                        // Notes
                        if (activity.notes.isNotBlank()) {
                            Divider()
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Notes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = activity.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                
                // Refueling Details
                if (activity.type == ActivityType.REFUELING && refuelingDetails != null) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Refueling Details",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            
                            Divider()
                            
                            DetailRow(
                                icon = Icons.Default.LocalGasStation,
                                label = "Volume",
                                value = "${refuelingDetails.liters} ${volumeUnit.getLabel()}"
                            )
                            
                            DetailRow(
                                icon = Icons.Default.AttachMoney,
                                label = "Price per ${volumeUnit.getLabel()}",
                                value = CurrencyUtils.getCurrencyByCode(currency).symbol + String.format("%.2f", refuelingDetails.pricePerLiter)
                            )
                            
                            DetailRow(
                                icon = Icons.Default.LocalGasStation,
                                label = "Fuel Type",
                                value = refuelingDetails.fuelType
                            )
                        }
                    }
                }
                
                // Images
                if (complete.images.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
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
                                    text = "Photos",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${complete.images.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            
                            Divider()
                            
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(complete.images.size) { index ->
                                    Card(
                                        modifier = Modifier
                                            .size(100.dp)
                                            .clickable { selectedImageIndex = index }
                                    ) {
                                        AsyncImage(
                                            model = File(complete.images[index].thumbnailPath),
                                            contentDescription = "Activity image",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        
        // Delete Activity Confirmation Dialog
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                icon = {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                title = { Text("Delete Activity?") },
                text = { Text("Are you sure you want to delete this activity? This action cannot be undone.") },
                confirmButton = {
                    Button(
                        onClick = {
                            scope.launch {
                                viewModel.deleteActivity(activityId)
                                showDeleteDialog = false
                                onNavigateBack()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
        
        // Fullscreen image dialog with navigation and zoom
if (selectedImageIndex != null) {
    val images = complete.images
    
    Dialog(
        onDismissRequest = { selectedImageIndex = null },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        var scale by remember { mutableStateOf(1f) }
        var offsetX by remember { mutableStateOf(0f) }
        var offsetY by remember { mutableStateOf(0f) }
        
        // Reset zoom when image changes
        LaunchedEffect(selectedImageIndex) {
            scale = 1f
            offsetX = 0f
            offsetY = 0f
        }
        
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Close button
            IconButton(
                onClick = { selectedImageIndex = null },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
                    .background(
                        Color.Black.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.medium
                    )
                    .zIndex(10f)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            
            // Image counter
            Text(
                text = "${selectedImageIndex!! + 1} / ${images.size}",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .background(
                        Color.Black.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.medium
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .zIndex(10f)
            )
            
            // Main image with zoom - FULL RESOLUTION with proper configuration
            val state = rememberTransformableState { zoomChange, panChange, _ ->
                scale = (scale * zoomChange).coerceIn(1f, 5f)
                
                if (scale > 1f) {
                    val maxX = (scale - 1f) * 1000f
                    val maxY = (scale - 1f) * 1000f
                    offsetX = (offsetX + panChange.x).coerceIn(-maxX, maxX)
                    offsetY = (offsetY + panChange.y).coerceIn(-maxY, maxY)
                } else {
                    offsetX = 0f
                    offsetY = 0f
                }
            }

            AsyncImage(
                model = coil.request.ImageRequest.Builder(context)
                    .data(File(images[selectedImageIndex!!].filePath))
                    .crossfade(true)
                    .size(coil.size.Size.ORIGINAL) // Force original size
                    .precision(coil.size.Precision.EXACT) // Exact size matching
                    .build(),
                contentDescription = "Full size image",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 80.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offsetX
                        translationY = offsetY
                    }
                    .transformable(state = state)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1f) {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    },
                contentScale = ContentScale.Fit
            )
            
            // Zoom indicator
            if (scale > 1f) {
                Text(
                    text = "${(scale * 100).toInt()}%",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                        .background(
                            Color.Black.copy(alpha = 0.5f),
                            shape = MaterialTheme.shapes.small
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .zIndex(10f)
                )
            }
            
            // Previous button (left arrow) - only show when not zoomed
            if (selectedImageIndex!! > 0 && scale == 1f) {
                IconButton(
                    onClick = { selectedImageIndex = selectedImageIndex!! - 1 },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(16.dp)
                        .size(64.dp)
                        .background(
                            Color.Black.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.medium
                        )
                        .zIndex(10f)
                ) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            
            // Next button (right arrow) - only show when not zoomed
            if (selectedImageIndex!! < images.size - 1 && scale == 1f) {
                IconButton(
                    onClick = { selectedImageIndex = selectedImageIndex!! + 1 },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(16.dp)
                        .size(64.dp)
                        .background(
                            Color.Black.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.medium
                        )
                        .zIndex(10f)
                ) {
                    Icon(
                        Icons.Default.ArrowForward,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            
            // Bottom action buttons - only show when not zoomed
            if (scale == 1f) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp)
                        .zIndex(10f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Download button - Save to gallery
                    IconButton(
                        onClick = {
                            scope.launch {
                                try {
                                    val imageFile = File(images[selectedImageIndex!!].filePath)
                                    
                                    if (!imageFile.exists()) {
                                        Toast.makeText(
                                            context,
                                            "Image file not found",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        return@launch
                                    }
                                    
                                    // Copy to Downloads folder using MediaStore
                                    val contentValues = android.content.ContentValues().apply {
                                        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "car_maintenance_${System.currentTimeMillis()}.jpg")
                                        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/CarMaintenance")
                                            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                                        }
                                    }
                                    
                                    val resolver = context.contentResolver
                                    val uri = resolver.insert(
                                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                        contentValues
                                    )
                                    
                                    if (uri != null) {
                                        resolver.openOutputStream(uri)?.use { outputStream ->
                                            imageFile.inputStream().use { inputStream ->
                                                inputStream.copyTo(outputStream)
                                            }
                                        }
                                        
                                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                            contentValues.clear()
                                            contentValues.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                                            resolver.update(uri, contentValues, null, null)
                                        }
                                        
                                        Toast.makeText(
                                            context,
                                            "✅ Image saved to Pictures/CarMaintenance",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Failed to save image",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    Toast.makeText(
                                        context,
                                        "Download failed: ${e.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.9f),
                                shape = MaterialTheme.shapes.medium
                            )
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Download image",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    
                    // Share button - FIXED with proper path resolution
                    IconButton(
                        onClick = {
                            scope.launch {
                                try {
                                    val imageFile = File(images[selectedImageIndex!!].filePath)
                                    
                                    // Debug logging
                                    println("Image file path: ${imageFile.absolutePath}")
                                    println("Image file exists: ${imageFile.exists()}")
                                    
                                    if (!imageFile.exists()) {
                                        Toast.makeText(
                                            context,
                                            "Image file not found",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        return@launch
                                    }
                                    
                                    // Try to get URI with FileProvider
                                    val uri = try {
                                        FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            imageFile
                                        )
                                    } catch (e: IllegalArgumentException) {
                                        // If FileProvider fails, copy to cache and share from there
                                        println("FileProvider failed: ${e.message}")
                                        
                                        val cacheFile = File(context.cacheDir, "share_${System.currentTimeMillis()}.jpg")
                                        imageFile.inputStream().use { input ->
                                            cacheFile.outputStream().use { output ->
                                                input.copyTo(output)
                                            }
                                        }
                                        
                                        FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            cacheFile
                                        )
                                    }
                                    
                                    println("Share URI: $uri")
                                    
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/jpeg"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share Image")
                                    )
                                    
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    Toast.makeText(
                                        context,
                                        "Failed to share: ${e.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                shape = MaterialTheme.shapes.medium
                            )
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = "Share image",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    
                    // Delete button
                    IconButton(
                        onClick = { showDeleteImageDialog = true },
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                                shape = MaterialTheme.shapes.medium
                            )
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete image",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }
}
        
        // Delete Image Confirmation Dialog
        if (showDeleteImageDialog && selectedImageIndex != null) {
            val imageToDelete = complete.images[selectedImageIndex!!]
            
            AlertDialog(
                onDismissRequest = { showDeleteImageDialog = false },
                icon = {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                title = { Text("Delete Photo?") },
                text = { Text("Are you sure you want to delete this photo? This action cannot be undone.") },
                confirmButton = {
                    Button(
                        onClick = {
                            scope.launch {
                                // Delete the image files
                                try {
                                    File(imageToDelete.filePath).delete()
                                    File(imageToDelete.thumbnailPath).delete()
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                                // Delete from database
                                viewModel.repository.deleteImage(imageToDelete)
                                showDeleteImageDialog = false
                                selectedImageIndex = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteImageDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    } ?: run {
        // Loading state
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }
}

@Composable
fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}