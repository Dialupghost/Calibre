package com.calibre.launcher.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "apps")
data class AppEntity(
    @PrimaryKey val componentKey: String, // package/class#userSerial
    val packageName: String,
    val activityName: String,
    val userSerial: Long,
    val isWorkProfile: Boolean,
    val systemLabel: String,
    val customAlias: String? = null,
    val isHidden: Boolean = false,
    val launchCount: Int = 0,
    val lastLaunchedAt: Long = 0L,
    val overrideColorHex: String? = null,
    val overrideScale: Float? = null,
    val overrideCase: String? = null, // UPPERCASE, LOWERCASE, TITLE, AS_IS
    val overrideFontId: String? = null
) {
    val displayName: String
        get() = customAlias?.takeIf { it.isNotBlank() } ?: systemLabel
}

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val categoryColorHex: String? = null,
    val overrideScale: Float? = null,
    val overrideCase: String? = null,
    val overrideFontId: String? = null
)

@Entity(
    tableName = "folder_members",
    primaryKeys = ["folderId", "componentKey"],
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("folderId"), Index("componentKey")]
)
data class FolderMemberEntity(
    val folderId: String,
    val componentKey: String,
    val sortOrder: Int
)

enum class DialSlotSection {
    PINNED_SOLO,
    FOLDER
}

@Entity(tableName = "dial_slots")
data class DialSlotEntity(
    @PrimaryKey val id: String,
    val section: String, // PINNED_SOLO | FOLDER
    val targetId: String, // componentKey or folderId
    val sortOrder: Int
)

@Entity(tableName = "imported_fonts")
data class ImportedFontEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val localFilePath: String,
    val supportsVariableAxes: Boolean = false
)

@Entity(tableName = "custom_themes")
data class CustomThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val subtitle: String,
    val bgHex: String,
    val restingHex: String,
    val activeHex: String,
    val accentHex: String,
    val accent2Hex: String? = null,
    val colorMode: String = "MONOCHROME_ACCENT",
    val createdAt: Long = System.currentTimeMillis()
)
