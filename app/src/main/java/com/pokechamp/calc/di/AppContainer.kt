package com.pokechamp.calc.di

import android.content.Context
import com.pokechamp.calc.data.local.CalcHistoryRepository
import com.pokechamp.calc.data.local.DataStoreUserPreferencesRepository
import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.PokeChampDatabase
import com.pokechamp.calc.data.local.RoomCalcHistoryRepository
import com.pokechamp.calc.data.local.RoomLocalPartyRepository
import com.pokechamp.calc.data.local.UserPreferencesRepository
import com.pokechamp.calc.data.master.AssetMasterDataSource
import com.pokechamp.calc.data.master.DirectoryOverrideMasterDataSource
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.data.master.MasterDataSource
import kotlinx.coroutines.CoroutineScope
import java.io.File

/**
 * Manual DI container owned by [com.pokechamp.calc.PokeChampApp].
 */
interface AppContainer {
    val database: PokeChampDatabase
    val localPartyRepository: LocalPartyRepository
    val calcHistoryRepository: CalcHistoryRepository
    val userPreferencesRepository: UserPreferencesRepository
    val masterDataSource: MasterDataSource
    val masterDataRepository: MasterDataRepository
}

class DefaultAppContainer(context: Context, scope: CoroutineScope) : AppContainer {
    private val appContext = context.applicationContext

    override val database: PokeChampDatabase by lazy {
        PokeChampDatabase.create(appContext)
    }

    override val localPartyRepository: LocalPartyRepository by lazy {
        RoomLocalPartyRepository(
            database = database,
            savedPokemonDao = database.savedPokemonDao(),
            partyDao = database.partyDao(),
            scope = scope
        )
    }

    override val calcHistoryRepository: CalcHistoryRepository by lazy {
        RoomCalcHistoryRepository(
            savedCalcResultDao = database.savedCalcResultDao()
        )
    }

    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(appContext)
    }

    override val masterDataSource: MasterDataSource by lazy {
        val assetFallback = AssetMasterDataSource(appContext, assetDir = "data")
        val overrideDir = File(appContext.filesDir, "master_data_override")
        DirectoryOverrideMasterDataSource(
            overrideDir = overrideDir,
            fallback = assetFallback
        )
    }

    override val masterDataRepository: MasterDataRepository by lazy {
        MasterDataRepository(dataSource = masterDataSource)
    }
}
