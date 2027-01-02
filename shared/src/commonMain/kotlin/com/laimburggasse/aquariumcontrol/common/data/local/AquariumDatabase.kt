/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Uwe Martin
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.laimburggasse.aquariumcontrol.common.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.laimburggasse.aquariumcontrol.balling.data.local.BallingHistoryDao
import com.laimburggasse.aquariumcontrol.balling.domain.model.BallingHistoryLogEntry
import com.laimburggasse.aquariumcontrol.common.domain.ControllerProfile
import com.laimburggasse.aquariumcontrol.common.util.DispatcherIO
import com.laimburggasse.aquariumcontrol.feed.data.local.FeedHistoryDao
import com.laimburggasse.aquariumcontrol.feed.domain.model.FeedHistoryLogEntry
import com.laimburggasse.aquariumcontrol.refill.data.local.RefillHistoryDao
import com.laimburggasse.aquariumcontrol.refill.domain.model.RefillHistoryLogEntry

@Database(
    entities = [
        ControllerProfile::class,
        RefillHistoryLogEntry::class,
        BallingHistoryLogEntry::class,
        FeedHistoryLogEntry::class
    ],
    version = 6,
    exportSchema = false
)
@ConstructedBy(AquariumDatabaseConstructor::class)
abstract class AquariumDatabase : RoomDatabase() {
    abstract fun controllerProfileDao(): ControllerProfileDao
    abstract fun refillHistoryDao(): RefillHistoryDao
    abstract fun ballingHistoryDao(): BallingHistoryDao
    abstract fun feedHistoryDao(): FeedHistoryDao
}

/**
 * Adds the non-null `aborted` boolean column (stored as SQLite INTEGER 0/1) to all three
 * local history log tables while preserving existing controller profiles and cached entries.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE BALLING_LOG ADD COLUMN aborted INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE FEED_LOG ADD COLUMN aborted INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE REFILL_LOG ADD COLUMN aborted INTEGER NOT NULL DEFAULT 0")
    }
}

fun getRoomDatabase(
    builder: RoomDatabase.Builder<AquariumDatabase>
): AquariumDatabase {
    return builder
        .addMigrations(MIGRATION_5_6)
        .setDriver(androidx.sqlite.driver.bundled.BundledSQLiteDriver())
        .setQueryCoroutineContext(DispatcherIO)
        .build()
}

// The Room KSP compiler generates the platform `actual` implementations automatically.
@Suppress("KotlinNoActualForExpect")
expect object AquariumDatabaseConstructor : RoomDatabaseConstructor<AquariumDatabase> {
    override fun initialize(): AquariumDatabase
}
