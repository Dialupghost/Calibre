package com.calibre.launcher.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM apps ORDER BY LOWER(COALESCE(customAlias, systemLabel)) ASC")
    fun observeAllApps(): Flow<List<AppEntity>>

    @Query("SELECT * FROM apps")
    suspend fun getAllApps(): List<AppEntity>

    @Query("SELECT * FROM apps WHERE componentKey = :key LIMIT 1")
    suspend fun getApp(key: String): AppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(apps: List<AppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: AppEntity)

    @Query("DELETE FROM apps WHERE componentKey NOT IN (:activeKeys)")
    suspend fun deleteMissing(activeKeys: List<String>)

    @Query("UPDATE apps SET customAlias = :alias WHERE componentKey = :key")
    suspend fun updateAlias(key: String, alias: String?)

    @Query("UPDATE apps SET isHidden = :hidden WHERE componentKey = :key")
    suspend fun updateHidden(key: String, hidden: Boolean)

    @Query("UPDATE apps SET launchCount = launchCount + 1, lastLaunchedAt = :timestamp WHERE componentKey = :key")
    suspend fun recordLaunch(key: String, timestamp: Long)

    @Query(
        "UPDATE apps SET overrideColorHex = :colorHex, overrideScale = :scale, " +
            "overrideCase = :textCase, overrideFontId = :fontId WHERE componentKey = :key"
    )
    suspend fun updateStyleOverride(
        key: String,
        colorHex: String?,
        scale: Float?,
        textCase: String?,
        fontId: String?
    )
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY title ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getFolders(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Delete
    suspend fun delete(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteById(folderId: String)

    @Query("SELECT * FROM folder_members ORDER BY folderId, sortOrder ASC")
    fun observeAllMembers(): Flow<List<FolderMemberEntity>>

    @Query("SELECT * FROM folder_members WHERE folderId = :folderId ORDER BY sortOrder ASC")
    suspend fun getMembersForFolder(folderId: String): List<FolderMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: FolderMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(members: List<FolderMemberEntity>)

    @Query("DELETE FROM folder_members WHERE folderId = :folderId AND componentKey = :componentKey")
    suspend fun removeMember(folderId: String, componentKey: String)

    @Query("DELETE FROM folder_members WHERE folderId = :folderId")
    suspend fun clearFolder(folderId: String)

    @Query("DELETE FROM folders")
    suspend fun clearAllFolders()
}

@Dao
interface DialSlotDao {
    @Query("SELECT * FROM dial_slots ORDER BY section ASC, sortOrder ASC")
    fun observeSlots(): Flow<List<DialSlotEntity>>

    @Query("SELECT * FROM dial_slots ORDER BY section ASC, sortOrder ASC")
    suspend fun getSlots(): List<DialSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(slot: DialSlotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(slots: List<DialSlotEntity>)

    @Query("DELETE FROM dial_slots WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM dial_slots WHERE targetId = :targetId")
    suspend fun deleteByTargetId(targetId: String)

    @Query("DELETE FROM dial_slots")
    suspend fun clearAll()
}

@Dao
interface ImportedFontDao {
    @Query("SELECT * FROM imported_fonts ORDER BY displayName ASC")
    fun observeFonts(): Flow<List<ImportedFontEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(font: ImportedFontEntity)

    @Query("DELETE FROM imported_fonts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomThemeDao {
    @Query("SELECT * FROM custom_themes ORDER BY createdAt DESC")
    fun observeCustomThemes(): Flow<List<CustomThemeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(theme: CustomThemeEntity)

    @Query("DELETE FROM custom_themes WHERE id = :id")
    suspend fun deleteById(id: String)
}
