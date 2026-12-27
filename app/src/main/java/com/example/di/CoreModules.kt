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
import com.example.core.network.AndroidNetworkMonitor
import com.example.core.network.ApiConfig
import com.example.core.network.BackendConfigurationInterceptor
import com.example.core.network.IdempotencyInterceptor
import com.example.core.network.NetworkConnectivityInterceptor
import com.example.core.network.NetworkMonitor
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

    @Binds
    @Singleton
    abstract fun bindNetworkMonitor(impl: AndroidNetworkMonitor): NetworkMonitor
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
        networkMonitor: NetworkMonitor,
        tokenStorage: SecureTokenStorage,
        tenantContextProvider: TenantContextProvider,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .addInterceptor(BackendConfigurationInterceptor(apiConfig))
        .addInterceptor(NetworkConnectivityInterceptor(networkMonitor))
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

    @Provides
    @Singleton
    fun provideAuthApiService(retrofit: Retrofit): com.example.feature.auth.data.remote.AuthApiService =
        retrofit.create(com.example.feature.auth.data.remote.AuthApiService::class.java)

    @Provides
    @Singleton
    fun provideBusinessApiService(retrofit: Retrofit): com.example.feature.business.data.remote.BusinessApiService =
        retrofit.create(com.example.feature.business.data.remote.BusinessApiService::class.java)

    @Provides
    @Singleton
    fun provideDashboardApiService(retrofit: Retrofit): com.example.feature.dashboard.data.remote.DashboardApiService =
        retrofit.create(com.example.feature.dashboard.data.remote.DashboardApiService::class.java)

    @Provides
    @Singleton
    fun provideCatalogApiService(retrofit: Retrofit): com.example.feature.catalog.data.remote.CatalogApiService =
        retrofit.create(com.example.feature.catalog.data.remote.CatalogApiService::class.java)

    @Provides
    @Singleton
    fun providePosApiService(retrofit: Retrofit): com.example.feature.pos.data.remote.PosApiService =
        retrofit.create(com.example.feature.pos.data.remote.PosApiService::class.java)

    @Provides
    @Singleton
    fun provideOperationsApiService(retrofit: Retrofit): com.example.feature.operations.data.remote.OperationsApiService =
        retrofit.create(com.example.feature.operations.data.remote.OperationsApiService::class.java)
}
