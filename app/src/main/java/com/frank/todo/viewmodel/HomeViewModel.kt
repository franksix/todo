package com.frank.todo.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.frank.todo.data.AppDatabase
import com.frank.todo.data.Project
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.getInstance(app).projectDao()

    val projects = dao.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createProject(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            dao.insertProject(Project(name = name.trim()))
        }
    }

    // 新增：批量删除项目
    fun deleteProjects(context: Context, projectIds: List<Long>) {
        if (projectIds.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                // 1. 查出这些项目下的所有图片，删除物理文件
                val images = dao.getImagesByProjectIds(projectIds)
                images.forEach { image ->
                    File(image.filePath).delete()
                }

                // 2. 删除这些项目的整个文件夹
                projectIds.forEach { id ->
                    File(context.filesDir, "projects/$id").deleteRecursively()
                }

                // 3. 删除数据库里的图片记录和项目记录
                dao.deleteImagesByProjectIds(projectIds)
                dao.deleteProjectsByIds(projectIds)
            }
        }
    }
}