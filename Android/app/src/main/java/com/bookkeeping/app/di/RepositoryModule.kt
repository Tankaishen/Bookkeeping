package com.bookkeeping.app.di

import com.bookkeeping.app.data.repository.*
import com.bookkeeping.app.domain.repository.*
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository
    @Binds @Singleton abstract fun bindLedgerRepository(impl: LedgerRepositoryImpl): LedgerRepository
    @Binds @Singleton abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository
    @Binds @Singleton abstract fun bindBillRepository(impl: BillRepositoryImpl): BillRepository
    @Binds @Singleton abstract fun bindStatisticsRepository(impl: StatisticsRepositoryImpl): StatisticsRepository
}
