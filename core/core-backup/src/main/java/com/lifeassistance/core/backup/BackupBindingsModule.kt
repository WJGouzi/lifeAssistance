package com.lifeassistance.core.backup

import com.lifeassistance.core.toolapi.BackupContributor
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupBindingsModule {
    @Multibinds
    abstract fun bindBackupContributors(): Set<BackupContributor>
}
