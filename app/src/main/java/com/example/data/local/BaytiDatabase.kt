package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface BaytiDao {

    // Households
    @Query("SELECT * FROM households ORDER BY updatedEpochMs DESC")
    fun observeHouseholds(): Flow<List<HouseholdEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHouseholds(items: List<HouseholdEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHousehold(item: HouseholdEntity)

    @Query("DELETE FROM households WHERE id = :id")
    suspend fun deleteHousehold(id: String)

    // Members
    @Query("SELECT * FROM household_members WHERE householdId = :householdId ORDER BY joinedEpochMs ASC")
    fun observeMembers(householdId: String): Flow<List<HouseholdMemberEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(items: List<HouseholdMemberEntity>)

    @Query("DELETE FROM household_members WHERE householdId = :householdId")
    suspend fun clearMembers(householdId: String)

    // Products
    @Query("SELECT * FROM products WHERE householdId = :householdId ORDER BY updatedEpochMs DESC")
    fun observeProducts(householdId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductById(productId: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(item: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(items: List<ProductEntity>)

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProduct(productId: String)

    @Query("DELETE FROM products WHERE householdId = :householdId AND id NOT IN (:keepIds)")
    suspend fun pruneProducts(householdId: String, keepIds: List<String>)

    @Query("DELETE FROM products WHERE householdId = :householdId")
    suspend fun clearProducts(householdId: String)

    // Packages
    @Query("SELECT * FROM packages WHERE householdId = :householdId ORDER BY createdEpochMs DESC")
    fun observePackages(householdId: String): Flow<List<PackageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackage(item: PackageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackages(items: List<PackageEntity>)

    @Query("DELETE FROM packages WHERE id = :packageId")
    suspend fun deletePackage(packageId: String)

    @Query("DELETE FROM packages WHERE productId = :productId")
    suspend fun deletePackagesForProduct(productId: String)

    @Query("DELETE FROM packages WHERE householdId = :householdId")
    suspend fun clearPackages(householdId: String)

    // Batches
    @Query("SELECT * FROM batches WHERE householdId = :householdId ORDER BY expirationEpochMs ASC")
    fun observeBatches(householdId: String): Flow<List<BatchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatch(item: BatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatches(items: List<BatchEntity>)

    @Query("DELETE FROM batches WHERE id = :batchId")
    suspend fun deleteBatch(batchId: String)

    @Query("DELETE FROM batches WHERE productId = :productId")
    suspend fun deleteBatchesForProduct(productId: String)

    @Query("DELETE FROM batches WHERE householdId = :householdId")
    suspend fun clearBatches(householdId: String)

    // Transactions
    @Query("SELECT * FROM transactions WHERE householdId = :householdId ORDER BY timestampEpochMs DESC")
    fun observeTransactions(householdId: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(item: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(items: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE householdId = :householdId")
    suspend fun clearTransactions(householdId: String)

    // Shopping List
    @Query("SELECT * FROM shopping_items WHERE householdId = :householdId ORDER BY status ASC, updatedEpochMs DESC")
    fun observeShoppingItems(householdId: String): Flow<List<ShoppingItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShoppingItem(item: ShoppingItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShoppingItems(items: List<ShoppingItemEntity>)

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteShoppingItem(itemId: String)

    @Query("DELETE FROM shopping_items WHERE householdId = :householdId")
    suspend fun clearShoppingItems(householdId: String)

    // Custom Metadata
    @Query("SELECT * FROM household_meta WHERE householdId = :householdId ORDER BY createdEpochMs ASC")
    fun observeMeta(householdId: String): Flow<List<HouseholdMetaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(item: HouseholdMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetaList(items: List<HouseholdMetaEntity>)

    @Query("DELETE FROM household_meta WHERE id = :id")
    suspend fun deleteMeta(id: String)

    @Query("DELETE FROM household_meta WHERE householdId = :householdId")
    suspend fun clearMeta(householdId: String)

    // Assistant Messages
    @Query("SELECT * FROM assistant_messages WHERE householdId = :householdId ORDER BY timestampEpochMs ASC")
    fun observeMessages(householdId: String): Flow<List<AssistantMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(item: AssistantMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(items: List<AssistantMessageEntity>)

    @Query("DELETE FROM assistant_messages WHERE householdId = :householdId")
    suspend fun clearMessages(householdId: String)

    // Complete local wipe on sign-out / account switch
    @Query("DELETE FROM households") suspend fun wipeHouseholds()
    @Query("DELETE FROM household_members") suspend fun wipeMembers()
    @Query("DELETE FROM products") suspend fun wipeProducts()
    @Query("DELETE FROM packages") suspend fun wipePackages()
    @Query("DELETE FROM batches") suspend fun wipeBatches()
    @Query("DELETE FROM transactions") suspend fun wipeTransactions()
    @Query("DELETE FROM shopping_items") suspend fun wipeShopping()
    @Query("DELETE FROM household_meta") suspend fun wipeMeta()
    @Query("DELETE FROM assistant_messages") suspend fun wipeMessages()
}

@Database(
    entities = [
        HouseholdEntity::class,
        HouseholdMemberEntity::class,
        ProductEntity::class,
        PackageEntity::class,
        BatchEntity::class,
        TransactionEntity::class,
        ShoppingItemEntity::class,
        HouseholdMetaEntity::class,
        AssistantMessageEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class BaytiDatabase : RoomDatabase() {
    abstract fun dao(): BaytiDao

    suspend fun clearAllUserData() {
        dao().wipeMessages()
        dao().wipeMeta()
        dao().wipeShopping()
        dao().wipeTransactions()
        dao().wipeBatches()
        dao().wipePackages()
        dao().wipeProducts()
        dao().wipeMembers()
        dao().wipeHouseholds()
    }

    companion object {
        @Volatile
        private var INSTANCE: BaytiDatabase? = null

        fun getInstance(context: Context): BaytiDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BaytiDatabase::class.java,
                    "bayti_stock.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
