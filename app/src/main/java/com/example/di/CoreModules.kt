package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.core.common.DefaultDispatcherProvider
import com.example.core.common.DispatcherProvider
import com.example.core.database.BusinessCacheDao
import com.example.core.database.SmartCommerceDatabase
import com.example.core.database.TenantRecordCacheDao
import com.example.core.datastore.AppPreferencesDataStore
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.BackendConfigurationInterceptor
import com.example.core.network.IdempotencyInterceptor
import com.example.core.network.SafeLoggingInterceptor
import com.example.core.network.SanctumAuthInterceptor
import com.example.core.network.StandardHeadersInterceptor
import com.example.core.network.TenantContextInterceptor
import com.example.core.network.TenantContextProvider
import com.example.core.security.AndroidKeystoreCryptoManager
import com.example.core.security.CryptoManager
import com.example.core.security.EncryptedDataStoreTokenStorage
import com.example.core.security.SecureTokenStorage
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CoreBindingsModule {

    @Binds
    @Singleton
    abstract fun bindCryptoManager(impl: AndroidKeystoreCryptoManager): CryptoManager

    @Binds
    @Singleton
    abstract fun bindSecureTokenStorage(impl: EncryptedDataStoreTokenStorage): SecureTokenStorage

    @Binds
    @Singleton
    abstract fun bindAppPreferencesRepository(impl: AppPreferencesDataStore): AppPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(impl: DefaultDispatcherProvider): DispatcherProvider
}

@Module
@InstallIn(SingletonComponent::class)
object CoreProvidesModule {

    @Provides
    @Singleton
    fun provideApiConfig(): ApiConfig = ApiConfig()

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Provides
    @Singleton
    fun provideOkHttpClient(
        apiConfig: ApiConfig,
        tokenStorage: SecureTokenStorage,
        tenantContextProvider: TenantContextProvider,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(BackendConfigurationInterceptor(apiConfig))
        .addInterceptor(StandardHeadersInterceptor(tenantContextProvider))
        .addInterceptor(SanctumAuthInterceptor(tokenStorage))
        .addInterceptor(TenantContextInterceptor(tenantContextProvider))
        .addInterceptor(IdempotencyInterceptor())
        .addInterceptor(SafeLoggingInterceptor())
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(
        apiConfig: ApiConfig,
        okHttpClient: OkHttpClient,
        moshi: Moshi,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(apiConfig.normalizedBaseUrl)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): SmartCommerceDatabase = Room.databaseBuilder(
        context,
        SmartCommerceDatabase::class.java,
        "smart_commerce_read_cache.db",
    ).fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    @Provides
    fun provideBusinessCacheDao(database: SmartCommerceDatabase): BusinessCacheDao =
        database.businessCacheDao()

    @Provides
    fun provideTenantRecordCacheDao(database: SmartCommerceDatabase): TenantRecordCacheDao =
        database.tenantRecordCacheDao()
}
