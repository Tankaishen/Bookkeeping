package com.bookkeeping.app.di

import android.content.Context
import androidx.room.Room
import com.bookkeeping.app.data.local.AppDatabase
import com.bookkeeping.app.data.local.dao.BillDao
import com.bookkeeping.app.data.local.dao.CategoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "bookkeeping.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideBillDao(db: AppDatabase): BillDao = db.billDao()
    @Provides fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()
}
