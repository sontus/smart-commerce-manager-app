package com.example.di

import com.example.feature.auth.data.AuthRepositoryImpl
import com.example.feature.auth.domain.AuthRepository
import com.example.feature.business.data.BusinessRepositoryImpl
import com.example.feature.business.domain.BusinessRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FeatureBindingsModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindBusinessRepository(impl: BusinessRepositoryImpl): BusinessRepository

    @Binds
    @Singleton
    abstract fun bindBusinessRbacRepository(
        impl: com.example.feature.business.data.BusinessRbacRepositoryImpl,
    ): com.example.feature.business.domain.BusinessRbacRepository

    @Binds
    @Singleton
    abstract fun bindDashboardRepository(
        impl: com.example.feature.dashboard.data.DashboardRepositoryImpl,
    ): com.example.feature.dashboard.domain.DashboardRepository
}
