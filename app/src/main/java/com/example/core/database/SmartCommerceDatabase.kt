package com.example.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Permitted read-only local cache of user businesses.
 * Never treated as authoritative over the Laravel 13 backend.
 */
@Entity(tableName = "cached_businesses")
data class CachedBusinessEntity(
    @PrimaryKey val id: String,
    val name: String,
    val businessType: String,
    val currencyCode: String,
    val subscriptionPlan: String,
    val roleName: String,
    val cachedAtEpochMs: Long,
)

/**
 * Permitted read-only local cache of branches, strictly partitioned by businessId.
 */
@Entity(
    tableName = "cached_branches",
    indices = [Index(value = ["businessId"])],
)
data class CachedBranchEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val name: String,
    val code: String,
    val city: String,
    val phone: String = "",
    val address: String = "",
    val status: String = "active",
    val isDefault: Boolean,
    val cachedAtEpochMs: Long,
)

/**
 * Business-scoped operational read-cache entries (catalog/dashboard snapshots).
 * Atomically cleared whenever the active business switches to prevent cross-business leakage.
 */
@Entity(
    tableName = "cached_tenant_records",
    primaryKeys = ["businessId", "recordType", "recordKey"],
    indices = [Index(value = ["businessId"])],
)
data class CachedTenantRecordEntity(
    val businessId: String,
    val recordType: String,
    val recordKey: String,
    val payloadJson: String,
    val cachedAtEpochMs: Long,
)

@Dao
interface BusinessCacheDao {
    @Query("SELECT * FROM cached_businesses ORDER BY name ASC")
    fun observeBusinesses(): Flow<List<CachedBusinessEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBusinesses(items: List<CachedBusinessEntity>)

    @Query("DELETE FROM cached_businesses")
    suspend fun clearBusinesses()

    @Query("SELECT * FROM cached_branches WHERE businessId = :businessId ORDER BY isDefault DESC, name ASC")
    fun observeBranchesForBusiness(businessId: String): Flow<List<CachedBranchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBranches(items: List<CachedBranchEntity>)

    @Query("DELETE FROM cached_branches WHERE businessId = :businessId")
    suspend fun clearBranchesForBusiness(businessId: String)

    @Query("DELETE FROM cached_branches")
    suspend fun clearAllBranches()
}

@Dao
interface TenantRecordCacheDao {
    @Query("SELECT * FROM cached_tenant_records WHERE businessId = :businessId AND recordType = :recordType")
    fun observeRecords(businessId: String, recordType: String): Flow<List<CachedTenantRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<CachedTenantRecordEntity>)

    @Query("DELETE FROM cached_tenant_records WHERE businessId = :businessId")
    suspend fun clearForBusiness(businessId: String)

    @Query("DELETE FROM cached_tenant_records")
    suspend fun clearAllRecords()
}

@Database(
    entities = [
        CachedBusinessEntity::class,
        CachedBranchEntity::class,
        CachedTenantRecordEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class SmartCommerceDatabase : RoomDatabase() {
    abstract fun businessCacheDao(): BusinessCacheDao
    abstract fun tenantRecordCacheDao(): TenantRecordCacheDao
}

/**
 * Enforces cross-business isolation at the local database layer.
 */
@Singleton
class TenantCacheCleaner @Inject constructor(
    private val database: SmartCommerceDatabase,
) {
    /**
     * Atomically clears all business-scoped operational caches when switching active business.
     */
    suspend fun clearBusinessScopedOperationalData() {
        database.withTransaction {
            database.tenantRecordCacheDao().clearAllRecords()
        }
    }

    /**
     * Atomically clears every local cache table upon sign-out or HTTP 401 expiration.
     */
    suspend fun clearAllOnLogout() {
        database.withTransaction {
            database.tenantRecordCacheDao().clearAllRecords()
            database.businessCacheDao().clearAllBranches()
            database.businessCacheDao().clearBusinesses()
        }
    }
}
