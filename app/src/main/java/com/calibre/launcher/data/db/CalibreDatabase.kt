package com.calibre.launcher.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AppEntity::class,
        FolderEntity::class,
        FolderMemberEntity::class,
        DialSlotEntity::class,
        ImportedFontEntity::class,
        CustomThemeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CalibreDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao
    abstract fun folderDao(): FolderDao
    abstract fun dialSlotDao(): DialSlotDao
    abstract fun importedFontDao(): ImportedFontDao
    abstract fun customThemeDao(): CustomThemeDao

    companion object {
        fun create(context: Context): CalibreDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CalibreDatabase::class.java,
                "calibre_launcher.db"
            ).fallbackToDestructiveMigration().build()
    }
}
