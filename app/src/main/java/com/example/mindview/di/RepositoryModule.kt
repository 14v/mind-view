package com.example.mindview.di

import com.example.mindview.data.document.SafDocumentAccessRepository
import com.example.mindview.data.mindmap.MmMindMapRepository
import com.example.mindview.data.recent.DataStoreRecentDocumentsRepository
import com.example.mindview.domain.repository.DocumentAccessRepository
import com.example.mindview.domain.repository.MindMapRepository
import com.example.mindview.domain.repository.RecentDocumentsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {

    @Binds
    @Singleton
    fun bindRecentDocumentsRepository(
        impl: DataStoreRecentDocumentsRepository,
    ): RecentDocumentsRepository

    @Binds
    @Singleton
    fun bindDocumentAccessRepository(
        impl: SafDocumentAccessRepository,
    ): DocumentAccessRepository

    @Binds
    @Singleton
    fun bindMindMapRepository(
        impl: MmMindMapRepository,
    ): MindMapRepository
}
