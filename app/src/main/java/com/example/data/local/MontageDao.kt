package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.MontageProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MontageDao {
    @Query("SELECT * FROM montage_projects ORDER BY updatedAt DESC")
    fun getAllProjects(): Flow<List<MontageProjectEntity>>

    @Query("SELECT * FROM montage_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: Long): MontageProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: MontageProjectEntity): Long

    @Update
    suspend fun updateProject(project: MontageProjectEntity)

    @Query("DELETE FROM montage_projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)
}
