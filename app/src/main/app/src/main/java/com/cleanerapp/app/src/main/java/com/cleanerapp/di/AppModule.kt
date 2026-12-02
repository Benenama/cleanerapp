package com.cleanerapp.di

import com.cleanerapp.domain.DuplicateFileDetector
import com.cleanerapp.domain.FileSystemScanner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideFileSystemScanner(): FileSystemScanner = FileSystemScanner()

    @Provides
    @Singleton
    fun provideDuplicateFileDetector(): DuplicateFileDetector = DuplicateFileDetector()
}
