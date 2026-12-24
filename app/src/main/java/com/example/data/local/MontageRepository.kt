package com.example.data.local

import com.example.data.model.MontagePlan
import com.example.data.model.MontageProjectEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

class MontageRepository(private val montageDao: MontageDao) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val planAdapter = moshi.adapter(MontagePlan::class.java)

    val allProjects: Flow<List<MontageProjectEntity>> = montageDao.getAllProjects()

    fun encodePlan(plan: MontagePlan): String = planAdapter.toJson(plan)

    fun decodePlan(json: String): MontagePlan? = runCatching {
        planAdapter.fromJson(json)
    }.getOrNull()

    suspend fun saveProject(project: MontageProjectEntity): Long =
        montageDao.insertProject(project)

    suspend fun updateProject(project: MontageProjectEntity) =
        montageDao.updateProject(project)

    suspend fun deleteProjectById(id: Long) =
        montageDao.deleteProjectById(id)
}
