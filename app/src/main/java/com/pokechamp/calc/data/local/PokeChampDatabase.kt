package com.pokechamp.calc.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pokechamp.calc.data.local.dao.PartyDao
import com.pokechamp.calc.data.local.dao.SavedCalcResultDao
import com.pokechamp.calc.data.local.dao.SavedPokemonDao
import com.pokechamp.calc.data.local.entity.PartyEntity
import com.pokechamp.calc.data.local.entity.PartySlotEntity
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity

@Database(
    entities = [
        SavedPokemonEntity::class,
        PartyEntity::class,
        PartySlotEntity::class,
        SavedCalcResultEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class PokeChampDatabase : RoomDatabase() {
    abstract fun savedPokemonDao(): SavedPokemonDao
    abstract fun partyDao(): PartyDao
    abstract fun savedCalcResultDao(): SavedCalcResultDao

    companion object {
        private const val DB_NAME = "pokechamp_calc.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_calc_results` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `titleJa` TEXT NOT NULL,
                        `attackerSpeciesId` TEXT NOT NULL,
                        `attackerNameJa` TEXT NOT NULL,
                        `attackerIsMega` INTEGER NOT NULL,
                        `defenderSpeciesId` TEXT NOT NULL,
                        `defenderNameJa` TEXT NOT NULL,
                        `defenderIsMega` INTEGER NOT NULL,
                        `moveId` TEXT NOT NULL,
                        `moveNameJa` TEXT NOT NULL,
                        `moveTypeName` TEXT NOT NULL,
                        `battleFormat` TEXT NOT NULL,
                        `defenderStartHpPercent` INTEGER NOT NULL,
                        `minDamage` INTEGER NOT NULL,
                        `maxDamage` INTEGER NOT NULL,
                        `defenderMaxHp` INTEGER NOT NULL,
                        `minPercent` REAL NOT NULL,
                        `maxPercent` REAL NOT NULL,
                        `koSummaryJa` TEXT NOT NULL,
                        `conditionsSummaryJa` TEXT NOT NULL,
                        `shareTextJa` TEXT NOT NULL,
                        `isTimeline` INTEGER NOT NULL,
                        `timelineStepCount` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_saved_calc_results_isPinned_createdAtMillis`
                    ON `saved_calc_results` (`isPinned`, `createdAtMillis`)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `saved_calc_results`")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_calc_results` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `titleJa` TEXT NOT NULL,
                        `attackerSpeciesId` TEXT NOT NULL,
                        `attackerNameJa` TEXT NOT NULL,
                        `attackerIsMega` INTEGER NOT NULL,
                        `defenderSpeciesId` TEXT NOT NULL,
                        `defenderNameJa` TEXT NOT NULL,
                        `defenderIsMega` INTEGER NOT NULL,
                        `moveId` TEXT NOT NULL,
                        `moveNameJa` TEXT NOT NULL,
                        `moveTypeName` TEXT NOT NULL,
                        `battleFormat` TEXT NOT NULL,
                        `defenderStartHpPercent` INTEGER NOT NULL,
                        `minDamage` INTEGER NOT NULL,
                        `maxDamage` INTEGER NOT NULL,
                        `defenderMaxHp` INTEGER NOT NULL,
                        `minPercent` REAL NOT NULL,
                        `maxPercent` REAL NOT NULL,
                        `koSummaryJa` TEXT NOT NULL,
                        `koVerdictName` TEXT NOT NULL,
                        `hitsToKoMax` INTEGER NOT NULL,
                        `spreadSummaryJa` TEXT NOT NULL,
                        `conditionsSummaryJa` TEXT NOT NULL,
                        `shareTextJa` TEXT NOT NULL,
                        `isTimeline` INTEGER NOT NULL,
                        `timelineStepCount` INTEGER NOT NULL,
                        `calcSnapshotJson` TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_saved_calc_results_isPinned_createdAtMillis`
                    ON `saved_calc_results` (`isPinned`, `createdAtMillis`)
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): PokeChampDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                PokeChampDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
        }
    }
}
