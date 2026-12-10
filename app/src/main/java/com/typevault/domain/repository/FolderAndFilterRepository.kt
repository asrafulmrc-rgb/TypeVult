package com.typevault.domain.repository

import com.typevault.domain.model.AppFilterRule
import com.typevault.domain.model.SmartFolder
import kotlinx.coroutines.flow.Flow

interface FolderAndFilterRepository {
    fun observeSmartFolders(): Flow<List<SmartFolder>>
    suspend fun upsertFolder(folder: SmartFolder): Long
    suspend fun deleteFolder(id: Long)

    fun observeExcludedApps(): Flow<List<AppFilterRule>>
    suspend fun isPackageExcluded(packageName: String): Boolean
    suspend fun setAppExcluded(rule: AppFilterRule)
}
