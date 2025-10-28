package com.example.car_maintenance.utils

import android.content.Context
import android.os.Environment
import com.example.car_maintenance.data.model.*
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupData(
    val version: Int = 1,
    val timestamp: Long = System.currentTimeMillis(),
    val cars: List<Car>,
    val activities: List<Activity>,
    val activityImages: List<ActivityImage>,
    val reminders: List<Reminder>,
    val refuelingDetails: List<RefuelingDetails>
)

object BackupUtils {
    
    private val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .create()
    
    private const val BACKUP_JSON_NAME = "backup.json"
    private const val IMAGES_DIR = "images/"
    private const val THUMBNAILS_DIR = "images/thumbnails/"
    private const val MAX_BACKUP_SIZE_MB = 500 // Maximum backup size in MB
    private const val BUFFER_SIZE = 8192 * 4 // 32KB buffer for better performance
    
    /**
     * Creates a backup ZIP file containing all app data and images
     * @param context Application context
     * @param backupData Data to backup
     * @return File object of created backup, or null if failed
     */
    suspend fun createBackup(
        context: Context,
        backupData: BackupData
    ): File? = withContext(Dispatchers.IO) {
        try {
            // Validate backup data
            if (backupData.cars.isEmpty()) {
                println("Cannot create backup: no cars to backup")
                return@withContext null
            }
            
            // Create backup directory
            val backupDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "CarMaintenance"
            )
            if (!backupDir.exists()) {
                backupDir.mkdirs()
            }
            
            // Create backup file with timestamp
            val dateFormat = SimpleDateFormat("yyyy_MM_dd_HHmmss", Locale.getDefault())
            val timestamp = dateFormat.format(Date())
            val backupFile = File(backupDir, "backup_$timestamp.zip")
            
            // Create ZIP file
            ZipOutputStream(BufferedOutputStream(FileOutputStream(backupFile), BUFFER_SIZE)).use { zipOut ->
                // Add JSON data
                val jsonData = gson.toJson(backupData)
                val jsonEntry = ZipEntry(BACKUP_JSON_NAME)
                zipOut.putNextEntry(jsonEntry)
                zipOut.write(jsonData.toByteArray(Charsets.UTF_8))
                zipOut.closeEntry()
                
                // Add images
                var addedImagesCount = 0
                var failedImagesCount = 0
                
                backupData.activityImages.forEach { image ->
                    val imageAdded = addFileToZip(zipOut, File(image.filePath), IMAGES_DIR)
                    val thumbnailAdded = addFileToZip(zipOut, File(image.thumbnailPath), THUMBNAILS_DIR)
                    
                    if (imageAdded && thumbnailAdded) {
                        addedImagesCount++
                    } else {
                        failedImagesCount++
                    }
                }
                
                // Log backup stats
                println("Backup created: ${backupData.cars.size} cars, ${backupData.activities.size} activities, $addedImagesCount images")
                if (failedImagesCount > 0) {
                    println("Warning: $failedImagesCount images failed to backup")
                }
            }
            
            // Verify backup file was created and has content
            if (!backupFile.exists() || backupFile.length() == 0L) {
                backupFile.delete()
                println("Backup creation failed: file is empty or doesn't exist")
                return@withContext null
            }
            
            // Check if backup size is reasonable
            val backupSizeMB = backupFile.length() / (1024 * 1024)
            if (backupSizeMB > MAX_BACKUP_SIZE_MB) {
                println("Warning: Backup size is ${backupSizeMB}MB (max recommended: ${MAX_BACKUP_SIZE_MB}MB)")
            }
            
            println("Backup successful: ${backupFile.name} (${formatFileSize(backupFile.length())})")
            backupFile
        } catch (e: Exception) {
            println("Backup creation failed: ${e.message}")
            e.printStackTrace()
            null
        }
    }
    
    /**
     * Adds a file to the ZIP archive
     * @param zipOut ZIP output stream
     * @param file File to add
     * @param pathPrefix Path prefix in ZIP
     * @return true if file was added successfully, false otherwise
     */
    private fun addFileToZip(zipOut: ZipOutputStream, file: File, pathPrefix: String): Boolean {
        if (!file.exists()) {
            return false
        }
        
        if (!file.canRead()) {
            return false
        }
        
        try {
            val entry = ZipEntry(pathPrefix + file.name)
            entry.size = file.length()
            zipOut.putNextEntry(entry)
            
            BufferedInputStream(FileInputStream(file), BUFFER_SIZE).use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                var len: Int
                while (input.read(buffer).also { len = it } > 0) {
                    zipOut.write(buffer, 0, len)
                }
            }
            
            zipOut.closeEntry()
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }
    
    /**
     * Restores data from a backup ZIP file
     * @param context Application context
     * @param backupFile Backup ZIP file to restore from
     * @return BackupData object if successful, null if failed
     */
    suspend fun restoreBackup(
        context: Context,
        backupFile: File
    ): BackupData? = withContext(Dispatchers.IO) {
        try {
            println("========== RESTORE BACKUP START ==========")
            println("Backup file path: ${backupFile.absolutePath}")
            println("Backup file exists: ${backupFile.exists()}")
            println("Backup file size: ${formatFileSize(backupFile.length())}")
            println("Backup file can read: ${backupFile.canRead()}")
            
            // Validate file exists and is readable
            if (!backupFile.exists()) {
                println("ERROR: Backup file does not exist")
                return@withContext null
            }
            
            if (backupFile.length() == 0L) {
                println("ERROR: Backup file is empty (0 bytes)")
                return@withContext null
            }
            
            // Set read permissions if needed
            if (!backupFile.canRead()) {
                println("Attempting to set read permissions...")
                backupFile.setReadable(true)
                if (!backupFile.canRead()) {
                    println("ERROR: Cannot read backup file (permission denied)")
                    return@withContext null
                }
            }
            
            // Validate it's a valid ZIP file
            var isValidZip = false
            try {
                ZipInputStream(BufferedInputStream(FileInputStream(backupFile), BUFFER_SIZE)).use { testZip ->
                    val firstEntry = testZip.nextEntry
                    if (firstEntry != null) {
                        isValidZip = true
                        println("ZIP file is valid, first entry: ${firstEntry.name}")
                    } else {
                        println("ERROR: ZIP file is empty")
                    }
                }
            } catch (e: Exception) {
                println("ERROR: Invalid ZIP file: ${e.message}")
                e.printStackTrace()
                return@withContext null
            }
            
            if (!isValidZip) {
                return@withContext null
            }
            
            var backupData: BackupData? = null
            val tempDir = File(context.cacheDir, "restore_temp_${System.currentTimeMillis()}")
            
            try {
                // Clean up temp directory if exists
                if (tempDir.exists()) {
                    println("Cleaning existing temp directory")
                    tempDir.deleteRecursively()
                }
                
                if (!tempDir.mkdirs()) {
                    println("ERROR: Failed to create temp directory")
                    return@withContext null
                }
                
                println("Created temp directory: ${tempDir.absolutePath}")
                
                // Extract ZIP file with better error handling
                var foundBackupJson = false
                var extractedFilesCount = 0
                var totalBytesExtracted = 0L
                
                ZipInputStream(BufferedInputStream(FileInputStream(backupFile), BUFFER_SIZE)).use { zipIn ->
                    generateSequence { zipIn.nextEntry }
                        .forEach { entry ->
                            try {
                                println("Processing ZIP entry: ${entry.name} (${entry.size} bytes)")
                                val filePath = File(tempDir, entry.name)
                                
                                // Security check: prevent path traversal
                                val canonicalPath = filePath.canonicalPath
                                val canonicalTempPath = tempDir.canonicalPath
                                if (!canonicalPath.startsWith(canonicalTempPath)) {
                                    println("SECURITY WARNING: Path traversal attempt detected: ${entry.name}")
                                    zipIn.closeEntry()
                                    return@forEach
                                }
                                
                                if (entry.isDirectory) {
                                    filePath.mkdirs()
                                    println("Created directory: ${filePath.name}")
                                } else {
                                    // Create parent directories
                                    filePath.parentFile?.mkdirs()
                                    
                                    if (entry.name == BACKUP_JSON_NAME) {
                                        foundBackupJson = true
                                        println("Found backup.json, reading...")
                                        
                                        // Read JSON data with better buffering
                                        val byteArrayOutputStream = ByteArrayOutputStream()
                                        val buffer = ByteArray(BUFFER_SIZE)
                                        var len: Int
                                        var totalBytes = 0L
                                        
                                        while (zipIn.read(buffer).also { len = it } > 0) {
                                            byteArrayOutputStream.write(buffer, 0, len)
                                            totalBytes += len
                                        }
                                        
                                        val jsonContent = byteArrayOutputStream.toString(Charsets.UTF_8.name())
                                        println("JSON content length: ${jsonContent.length} chars ($totalBytes bytes)")
                                        
                                        // Validate JSON is not empty
                                        if (jsonContent.isBlank()) {
                                            println("ERROR: backup.json is empty")
                                            zipIn.closeEntry()
                                            return@withContext null
                                        }
                                        
                                        try {
                                            backupData = gson.fromJson(jsonContent, BackupData::class.java)
                                            println("✓ Parsed backup data successfully")
                                            println("  - Version: ${backupData?.version}")
                                            println("  - Timestamp: ${backupData?.timestamp?.let { Date(it) }}")
                                            println("  - Cars: ${backupData?.cars?.size ?: 0}")
                                            println("  - Activities: ${backupData?.activities?.size ?: 0}")
                                            println("  - Images: ${backupData?.activityImages?.size ?: 0}")
                                            println("  - Reminders: ${backupData?.reminders?.size ?: 0}")
                                            println("  - Refueling Details: ${backupData?.refuelingDetails?.size ?: 0}")
                                            
                                            // Print actual data for debugging
                                            println("========== BACKUP DATA DETAILS ==========")
                                            backupData?.cars?.forEach { car ->
                                                println("  Car: id=${car.id}, brand='${car.brand}', model='${car.model}', year=${car.year}")
                                            }
                                            println("  First 5 activities:")
                                            backupData?.activities?.take(5)?.forEach { activity ->
                                                println("    Activity: id=${activity.id}, carId=${activity.carId}, type=${activity.type}")
                                            }
                                            println("=========================================")
                                            
                                            // Validate backup data structure
                                            if (!validateBackupData(backupData)) {
                                                println("ERROR: Backup data validation failed")
                                                zipIn.closeEntry()
                                                return@withContext null
                                            }
                                            
                                        } catch (e: JsonSyntaxException) {
                                            println("ERROR: Invalid JSON syntax: ${e.message}")
                                            e.printStackTrace()
                                            zipIn.closeEntry()
                                            return@withContext null
                                        } catch (e: Exception) {
                                            println("ERROR: Failed to parse JSON: ${e.message}")
                                            e.printStackTrace()
                                            zipIn.closeEntry()
                                            return@withContext null
                                        }
                                    } else {
                                        // Extract image/thumbnail files with buffering
                                        println("Extracting file: ${entry.name}")
                                        
                                        BufferedOutputStream(FileOutputStream(filePath), BUFFER_SIZE).use { output ->
                                            val buffer = ByteArray(BUFFER_SIZE)
                                            var len: Int
                                            var fileBytes = 0L
                                            
                                            while (zipIn.read(buffer).also { len = it } > 0) {
                                                output.write(buffer, 0, len)
                                                fileBytes += len
                                            }
                                            
                                            totalBytesExtracted += fileBytes
                                            extractedFilesCount++
                                            println("✓ Extracted: ${filePath.name} (${formatFileSize(fileBytes)})")
                                        }
                                    }
                                }
                                
                                zipIn.closeEntry()
                                
                            } catch (e: Exception) {
                                println("ERROR processing entry ${entry.name}: ${e.message}")
                                e.printStackTrace()
                                try {
                                    zipIn.closeEntry()
                                } catch (ex: Exception) {
                                    // Ignore
                                }
                            }
                        }
                }
                
                println("Extraction complete: $extractedFilesCount files (${formatFileSize(totalBytesExtracted)})")
                
                // Validate that backup.json was found
                if (!foundBackupJson) {
                    println("ERROR: No backup.json found in ZIP file")
                    return@withContext null
                }
                
                if (backupData == null) {
                    println("ERROR: Backup data is null after parsing")
                    return@withContext null
                }
                
                // Restore images to proper locations
                var restoredImagesCount = 0
                var failedImagesCount = 0
                
                backupData?.let { data ->
                    val imagesDir = File(tempDir, "images")
                    val thumbnailsDir = File(tempDir, "images/thumbnails")
                    
                    println("Restoring ${data.activityImages.size} images...")
                    println("Images dir exists: ${imagesDir.exists()}")
                    println("Thumbnails dir exists: ${thumbnailsDir.exists()}")
                    
                    data.activityImages.forEach { image ->
                        try {
                            val originalFileName = File(image.filePath).name
                            val thumbnailFileName = File(image.thumbnailPath).name
                                                        val originalFile = File(imagesDir, originalFileName)
                            val thumbnailFile = File(thumbnailsDir, thumbnailFileName)
                            
                            var imageRestored = false
                            var thumbnailRestored = false
                            
                            if (originalFile.exists() && originalFile.canRead()) {
                                val destFile = File(image.filePath)
                                destFile.parentFile?.mkdirs()
                                
                                BufferedInputStream(FileInputStream(originalFile), BUFFER_SIZE).use { input ->
                                    BufferedOutputStream(FileOutputStream(destFile), BUFFER_SIZE).use { output ->
                                        val buffer = ByteArray(BUFFER_SIZE)
                                        var len: Int
                                        while (input.read(buffer).also { len = it } > 0) {
                                            output.write(buffer, 0, len)
                                        }
                                    }
                                }
                                
                                imageRestored = true
                                println("✓ Restored image: ${destFile.name}")
                            } else {
                                println("⚠ Image file not found in backup: $originalFileName")
                            }
                            
                            if (thumbnailFile.exists() && thumbnailFile.canRead()) {
                                val destFile = File(image.thumbnailPath)
                                destFile.parentFile?.mkdirs()
                                
                                BufferedInputStream(FileInputStream(thumbnailFile), BUFFER_SIZE).use { input ->
                                    BufferedOutputStream(FileOutputStream(destFile), BUFFER_SIZE).use { output ->
                                        val buffer = ByteArray(BUFFER_SIZE)
                                        var len: Int
                                        while (input.read(buffer).also { len = it } > 0) {
                                            output.write(buffer, 0, len)
                                        }
                                    }
                                }
                                
                                thumbnailRestored = true
                                println("✓ Restored thumbnail: ${destFile.name}")
                            } else {
                                println("⚠ Thumbnail file not found in backup: $thumbnailFileName")
                            }
                            
                            if (imageRestored && thumbnailRestored) {
                                restoredImagesCount++
                            } else if (imageRestored || thumbnailRestored) {
                                // Count partial success
                                restoredImagesCount++
                                failedImagesCount++
                            } else {
                                failedImagesCount++
                            }
                            
                        } catch (e: Exception) {
                            println("ERROR restoring image: ${e.message}")
                            e.printStackTrace()
                            failedImagesCount++
                        }
                    }
                }
                
                println("Images restored: $restoredImagesCount, failed: $failedImagesCount")
                println("========== RESTORE BACKUP SUCCESS ==========")
                
                backupData
                
            } catch (e: Exception) {
                println("========== RESTORE BACKUP FAILED ==========")
                println("ERROR: ${e.message}")
                e.printStackTrace()
                null
            } finally {
                // Clean up temp directory
                try {
                    if (tempDir.exists()) {
                        println("Cleaning up temp directory...")
                        val deleted = tempDir.deleteRecursively()
                        println(if (deleted) "✓ Temp directory cleaned" else "⚠ Failed to clean temp directory")
                    }
                } catch (e: Exception) {
                    println("Warning: Failed to clean up temp directory: ${e.message}")
                }
            }
            
        } catch (e: Exception) {
            println("========== RESTORE BACKUP EXCEPTION ==========")
            println("FATAL ERROR: ${e.message}")
            e.printStackTrace()
            null
        }
    }
    
    /**
     * Validates the backup file before attempting to restore
     * @param backupFile File to validate
     * @return true if valid, false otherwise
     */
    private fun validateBackupFile(file: File): Boolean {
        // Check file exists
        if (!file.exists()) {
            println("Backup file does not exist")
            return false
        }
        
        // Check file is readable
        if (!file.canRead()) {
            println("Cannot read backup file")
            // Try to set readable
            file.setReadable(true)
            if (!file.canRead()) {
                return false
            }
        }
        
        // Check file size is not zero
        if (file.length() == 0L) {
            println("Backup file is empty")
            return false
        }
        
        // Check file size is reasonable (not too large)
        val fileSizeMB = file.length() / (1024 * 1024)
        if (fileSizeMB > MAX_BACKUP_SIZE_MB) {
            println("Backup file is too large: ${fileSizeMB}MB (max: ${MAX_BACKUP_SIZE_MB}MB)")
            return false
        }
        
        // Check it's a valid ZIP file by trying to read first entry
        try {
            ZipInputStream(BufferedInputStream(FileInputStream(file), BUFFER_SIZE)).use { zipIn ->
                val firstEntry = zipIn.nextEntry
                if (firstEntry == null) {
                    println("Backup file is not a valid ZIP or is empty")
                    return false
                }
            }
        } catch (e: Exception) {
            println("Invalid ZIP file: ${e.message}")
            return false
        }
        
        return true
    }
    
    /**
     * Validates the backup data structure
     * @param backupData Data to validate
     * @return true if valid, false otherwise
     */
    private fun validateBackupData(backupData: BackupData?): Boolean {
        println("========== VALIDATING BACKUP DATA ==========")
        
        if (backupData == null) {
            println("ERROR: Backup data is null")
            return false
        }
        
        // Check version is supported
        println("Checking version: ${backupData.version}")
        if (backupData.version < 1 || backupData.version > 1) {
            println("ERROR: Unsupported backup version: ${backupData.version}")
            return false
        }
        println("✓ Version OK")
        
        // Check timestamp is reasonable
        val currentTime = System.currentTimeMillis()
        val tenYearsInMs = 10L * 365 * 24 * 60 * 60 * 1000
        println("Checking timestamp: ${Date(backupData.timestamp)}")
        if (backupData.timestamp > currentTime + (24 * 60 * 60 * 1000) || 
            backupData.timestamp < (currentTime - tenYearsInMs)) {
            println("⚠ WARNING: Backup timestamp is suspicious: ${Date(backupData.timestamp)}")
            // Don't fail, just warn
        }
        println("✓ Timestamp OK")
        
        // Check cars list is not empty
        println("Checking cars count: ${backupData.cars.size}")
        if (backupData.cars.isEmpty()) {
            println("ERROR: Backup contains no cars")
            return false
        }
        println("✓ Cars count OK")
        
        // Validate car data
        println("Validating ${backupData.cars.size} cars...")
        backupData.cars.forEachIndexed { index, car ->
            println("  Validating car $index: id=${car.id}, brand='${car.brand}', model='${car.model}', year=${car.year}")
            
            if (car.brand.isBlank()) {
                println("ERROR: Car at index $index has blank brand")
                return false
            }
            
            if (car.model.isBlank()) {
                println("ERROR: Car at index $index has blank model")
                return false
            }
            
            if (car.year < 1900 || car.year > 2100) {
                println("ERROR: Invalid car year at index $index: ${car.year}")
                return false
            }
        }
        println("✓ All ${backupData.cars.size} cars validated")
        
        // Validate activities reference valid cars
        val carIds = backupData.cars.map { it.id }.toSet()
        println("Valid car IDs: $carIds")
        println("Validating ${backupData.activities.size} activities...")
        
        backupData.activities.forEachIndexed { index, activity ->
            if (activity.carId !in carIds) {
                println("ERROR: Activity at index $index references non-existent car ID: ${activity.carId}")
                println("       Activity details: id=${activity.id}, type=${activity.type}, carId=${activity.carId}")
                println("       Available car IDs: $carIds")
                return false
            }
        }
        println("✓ All ${backupData.activities.size} activities validated")
        
        // Validate images reference valid activities
        val activityIds = backupData.activities.map { it.id }.toSet()
        println("Valid activity IDs count: ${activityIds.size}")
        println("Validating ${backupData.activityImages.size} images...")
        
        backupData.activityImages.forEachIndexed { index, image ->
            if (image.activityId !in activityIds) {
                println("ERROR: Image at index $index references non-existent activity: ${image.activityId}")
                println("       Available activity IDs: ${activityIds.take(10)}...")
                return false
            }
        }
        println("✓ All ${backupData.activityImages.size} images validated")
        
        // Validate reminders reference valid cars (LENIENT - warn but don't fail)
        println("Validating ${backupData.reminders.size} reminders...")
        var invalidRemindersCount = 0
        backupData.reminders.forEachIndexed { index, reminder ->
            if (reminder.carId !in carIds) {
                println("⚠ WARNING: Reminder at index $index references non-existent car: ${reminder.carId}")
                println("            Available car IDs in backup: $carIds")
                println("            This reminder will be skipped during restore")
                invalidRemindersCount++
            }
        }
        if (invalidRemindersCount > 0) {
            println("⚠ Found $invalidRemindersCount invalid reminders (will be skipped)")
        }
        println("✓ Reminders validated: ${backupData.reminders.size - invalidRemindersCount} valid, $invalidRemindersCount will be skipped")
        
        // Validate refueling details reference valid activities (LENIENT - warn but don't fail)
        println("Validating ${backupData.refuelingDetails.size} refueling details...")
        var invalidRefuelingCount = 0
        backupData.refuelingDetails.forEachIndexed { index, details ->
            if (details.activityId !in activityIds) {
                println("⚠ WARNING: Refueling details at index $index reference non-existent activity: ${details.activityId}")
                println("            This refueling detail will be skipped during restore")
                invalidRefuelingCount++
            }
        }
        if (invalidRefuelingCount > 0) {
            println("⚠ Found $invalidRefuelingCount invalid refueling details (will be skipped)")
        }
        println("✓ Refueling details validated: ${backupData.refuelingDetails.size - invalidRefuelingCount} valid, $invalidRefuelingCount will be skipped")
        
        println("========== VALIDATION SUCCESS ==========")
        println("✓ Backup data validation passed:")
        println("  - ${backupData.cars.size} cars")
        println("  - ${backupData.activities.size} activities")
        println("  - ${backupData.activityImages.size} images")
        println("  - ${backupData.reminders.size - invalidRemindersCount} valid reminders ($invalidRemindersCount skipped)")
        println("  - ${backupData.refuelingDetails.size - invalidRefuelingCount} valid refueling details ($invalidRefuelingCount skipped)")
        println("=========================================")
        
        return true
    }
    
    /**
     * Calculates the estimated size of a backup
     * @param backupData Data to calculate size for
     * @return Size in bytes
     */
    fun getBackupSize(backupData: BackupData): Long {
        var size = 0L
        
        try {
            // Estimate JSON size
            val jsonSize = gson.toJson(backupData).toByteArray(Charsets.UTF_8).size.toLong()
            size += jsonSize
            
            // Add actual image file sizes
            backupData.activityImages.forEach { image ->
                val imageFile = File(image.filePath)
                val thumbFile = File(image.thumbnailPath)
                
                if (imageFile.exists()) {
                    size += imageFile.length()
                }
                if (thumbFile.exists()) {
                    size += thumbFile.length()
                }
            }
            
            // Add ~10% overhead for ZIP compression metadata
            size = (size * 1.1).toLong()
            
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return size
    }
    
    /**
     * Formats file size for human-readable display
     * @param bytes Size in bytes
     * @return Formatted string (e.g., "15.5 MB")
     */
    fun formatFileSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        
        return when {
            gb >= 1 -> String.format("%.2f GB", gb)
            mb >= 1 -> String.format("%.2f MB", mb)
            kb >= 1 -> String.format("%.2f KB", kb)
            else -> "$bytes B"
        }
    }
    
    /**
     * Gets information about a backup file
     * @param backupFile Backup file to analyze
     * @return Map with backup information, or null if invalid
     */
    suspend fun getBackupInfo(backupFile: File): Map<String, String>? = withContext(Dispatchers.IO) {
        try {
            if (!validateBackupFile(backupFile)) {
                return@withContext null
            }
            
            var backupData: BackupData? = null
            
            ZipInputStream(BufferedInputStream(FileInputStream(backupFile), BUFFER_SIZE)).use { zipIn ->
                generateSequence { zipIn.nextEntry }
                    .firstOrNull { it.name == BACKUP_JSON_NAME }
                    ?.let {
                        val byteArrayOutputStream = ByteArrayOutputStream()
                        val buffer = ByteArray(BUFFER_SIZE)
                        var len: Int
                        
                        while (zipIn.read(buffer).also { len = it } > 0) {
                            byteArrayOutputStream.write(buffer, 0, len)
                        }
                        
                        val jsonContent = byteArrayOutputStream.toString(Charsets.UTF_8.name())
                        
                        try {
                            backupData = gson.fromJson(jsonContent, BackupData::class.java)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
            }
            
            backupData?.let { data ->
                val info = mutableMapOf<String, String>()
                info["File Name"] = backupFile.name
                info["File Size"] = formatFileSize(backupFile.length())
                info["Backup Date"] = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                    .format(Date(data.timestamp))
                info["Version"] = data.version.toString()
                info["Cars"] = data.cars.size.toString()
                info["Activities"] = data.activities.size.toString()
                info["Images"] = data.activityImages.size.toString()
                info["Reminders"] = data.reminders.size.toString()
                
                // Calculate total cost
                val totalCost = data.activities.sumOf { it.cost }
                info["Total Cost"] = String.format("%.2f", totalCost)
                
                info
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    /**
     * Lists all available backup files in the backup directory
     * @return List of backup files, sorted by date (newest first)
     */
    fun listBackupFiles(): List<File> {
        val backupDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "CarMaintenance"
        )
        
        if (!backupDir.exists() || !backupDir.isDirectory) {
            return emptyList()
        }
        
        return backupDir.listFiles { file ->
            file.isFile && file.name.startsWith("backup_") && file.name.endsWith(".zip")
        }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }
    
    /**
     * Deletes old backup files, keeping only the most recent N backups
     * @param keepCount Number of backups to keep
     * @return Number of backups deleted
     */
    fun cleanOldBackups(keepCount: Int = 5): Int {
        val backups = listBackupFiles()
        
        if (backups.size <= keepCount) {
            return 0
        }
        
        val toDelete = backups.drop(keepCount)
        var deletedCount = 0
        
        toDelete.forEach { file ->
            try {
                if (file.delete()) {
                    deletedCount++
                    println("Deleted old backup: ${file.name}")
                }
            } catch (e: Exception) {
                println("Failed to delete backup ${file.name}: ${e.message}")
            }
        }
        
        return deletedCount
    }
    
    /**
     * Checks if there's enough storage space for a backup
     * @param estimatedSize Estimated backup size in bytes
     * @return true if there's enough space, false otherwise
     */
    fun hasEnoughSpace(estimatedSize: Long): Boolean {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val availableSpace = downloadDir.usableSpace
        
        // Require at least 2x the estimated size for safety
        val requiredSpace = estimatedSize * 2
        
        return availableSpace >= requiredSpace
    }
    
    /**
     * Gets the backup directory path
     * @return Path to backup directory
     */
    fun getBackupDirectory(): String {
        return File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "CarMaintenance"
        ).absolutePath
    }
    
    /**
     * Validates backup integrity by checking if it can be read and parsed
     * @param backupFile File to validate
     * @return Pair of (isValid, errorMessage)
     */
    suspend fun validateBackupIntegrity(backupFile: File): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            println("Validating backup file integrity...")
            
            // Step 1: Validate file
            if (!validateBackupFile(backupFile)) {
                return@withContext Pair(false, "Invalid backup file")
            }
            
            // Step 2: Try to parse JSON
            var backupData: BackupData? = null
            var foundJson = false
            
            ZipInputStream(BufferedInputStream(FileInputStream(backupFile), BUFFER_SIZE)).use { zipIn ->
                generateSequence { zipIn.nextEntry }
                    .forEach { entry ->
                        if (entry.name == BACKUP_JSON_NAME) {
                            foundJson = true
                            
                            val byteArrayOutputStream = ByteArrayOutputStream()
                            val buffer = ByteArray(BUFFER_SIZE)
                            var len: Int
                            
                            while (zipIn.read(buffer).also { len = it } > 0) {
                                byteArrayOutputStream.write(buffer, 0, len)
                            }
                            
                            val jsonContent = byteArrayOutputStream.toString(Charsets.UTF_8.name())
                            
                            try {
                                backupData = gson.fromJson(jsonContent, BackupData::class.java)
                            } catch (e: JsonSyntaxException) {
                                return@withContext Pair(false, "Corrupted backup data: ${e.message}")
                            }
                        }
                    }
            }
            
            if (!foundJson) {
                return@withContext Pair(false, "Backup file missing required data")
            }
            
            // Step 3: Validate data structure
            if (!validateBackupData(backupData)) {
                return@withContext Pair(false, "Invalid backup data structure")
            }
            
            // Step 4: Check if images are present (warn if missing, don't fail)
            var missingImages = 0
            var foundImages = 0
            
            ZipInputStream(BufferedInputStream(FileInputStream(backupFile), BUFFER_SIZE)).use { zipIn ->
                val imageFiles = mutableSetOf<String>()
                
                generateSequence { zipIn.nextEntry }
                    .forEach { entry ->
                        if (entry.name.startsWith(IMAGES_DIR) && !entry.isDirectory) {
                            imageFiles.add(File(entry.name).name)
                        }
                    }
                
                backupData?.activityImages?.forEach { image ->
                    val imageFileName = File(image.filePath).name
                    val thumbnailFileName = File(image.thumbnailPath).name
                    
                    if (imageFileName in imageFiles || thumbnailFileName in imageFiles) {
                        foundImages++
                    } else {
                        missingImages++
                    }
                }
            }
            
            println("Validation complete: ${backupData?.activityImages?.size} images referenced, $foundImages in backup, $missingImages missing")
            
            if (missingImages > 0 && foundImages == 0) {
                return@withContext Pair(
                    false,
                    "Backup contains no images (${missingImages} images missing)"
                )
            }
            
            if (missingImages > 0) {
                return@withContext Pair(
                    true, 
                    "Valid backup, but $missingImages images are missing (they may have been deleted)"
                )
            }
            
            Pair(true, "Backup is valid and complete")
            
        } catch (e: Exception) {
            println("Validation error: ${e.message}")
            e.printStackTrace()
            Pair(false, "Error validating backup: ${e.message}")
        }
    }
    
    /**
     * Creates a quick backup summary for display
     * @param backupData Backup data to summarize
     * @return Formatted summary string
     */
    fun getBackupSummary(backupData: BackupData): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val backupDate = dateFormat.format(Date(backupData.timestamp))
        
        val totalCost = backupData.activities.sumOf { it.cost }
        val estimatedSize = formatFileSize(getBackupSize(backupData))
        
        return buildString {
            appendLine("Backup Summary")
            appendLine("─────────────────")
            appendLine("Date: $backupDate")
            appendLine("Cars: ${backupData.cars.size}")
            appendLine("Activities: ${backupData.activities.size}")
            appendLine("Images: ${backupData.activityImages.size}")
            appendLine("Reminders: ${backupData.reminders.size}")
            appendLine("Total Cost: ${"%.2f".format(totalCost)}")
            appendLine("Estimated Size: $estimatedSize")
        }
    }
}
                