package com.frank.todo.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY createdAt DESC")
    fun observeProjects(): Flow<List<Project>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getProject(id: Long): Project?

    @Insert
    suspend fun insertProject(project: Project): Long

    @Query("SELECT * FROM images WHERE projectId = :projectId ORDER BY sortOrder ASC")
    fun observeImages(projectId: Long): Flow<List<ProjectImage>>

    @Query("SELECT * FROM images WHERE projectId = :projectId ORDER BY sortOrder ASC LIMIT 1")
    suspend fun getFirstImage(projectId: Long): ProjectImage?

    @Query("SELECT COUNT(*) FROM images WHERE projectId = :projectId")
    suspend fun getImageCount(projectId: Long): Int

    @Insert
    suspend fun insertImages(images: List<ProjectImage>)

    // ======= 新增：用于批量删除 =======
    @Query("SELECT * FROM images WHERE projectId IN (:projectIds)")
    suspend fun getImagesByProjectIds(projectIds: List<Long>): List<ProjectImage>

    @Query("DELETE FROM images WHERE projectId IN (:projectIds)")
    suspend fun deleteImagesByProjectIds(projectIds: List<Long>)

    @Query("DELETE FROM projects WHERE id IN (:projectIds)")
    suspend fun deleteProjectsByIds(projectIds: List<Long>)
}