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

package com.laimburggasse.aquariumcontrol.common.data.repository

import com.laimburggasse.aquariumcontrol.common.data.local.ControllerProfileDao
import com.laimburggasse.aquariumcontrol.common.domain.ControllerProfile
import com.laimburggasse.aquariumcontrol.common.domain.repository.ServerProfileRepository
import kotlinx.coroutines.flow.Flow
import me.tatarka.inject.annotations.Inject
import com.laimburggasse.aquariumcontrol.common.di.ApplicationScope

/**
 * Implementation of [ServerProfileRepository] handling persistence of controller profiles.
 *
 * @property dao The Room DAO for controller profiles.
 */
// [impl->SW_REQ__android__kmp_controller_profiles_and_session]
@ApplicationScope
class ServerProfileRepositoryImpl @Inject constructor(
    private val dao: ControllerProfileDao
) : ServerProfileRepository {
    /**
     * A flow emitting the complete list of all saved controller profiles.
     */
    override val allProfiles: Flow<List<ControllerProfile>> = dao.getAllControllerProfiles()

    /**
     * Adds a new profile to the local database.
     *
     * @param profile The [ControllerProfile] entity to save.
     * @return The unique ID generated for the new profile.
     */
    override suspend fun addProfile(profile: ControllerProfile): Long {
        return dao.upsertControllerProfile(profile)
    }

    /**
     * Updates an existing profile in the local database.
     *
     * @param profile The [ControllerProfile] entity with updated values.
     */
    override suspend fun updateProfile(profile: ControllerProfile) {
        dao.upsertControllerProfile(profile)
    }

    /**
     * Removes a profile from the local database.
     *
     * @param profile The [ControllerProfile] entity to delete.
     */
    override suspend fun deleteProfile(profile: ControllerProfile) {
        dao.deleteControllerProfile(profile)
    }
}
