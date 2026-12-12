package com.frank.todo.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frank.todo.data.Project
import com.frank.todo.data.ProjectDao
import com.frank.todo.data.ProjectImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ProjectDetailViewModel(
    private val dao: ProjectDao,
    private val projectId: Long
) : ViewModel() {

    private val _project = MutableStateFlow<Project?>(null)
    val project: StateFlow<Project?> = _project

    val images = dao.observeImages(projectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch { _project.value = dao.getProject(projectId) }
    }

    fun importImages(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val dir = File(context.filesDir, "projects/$projectId").apply { mkdirs() }
                val startOrder = dao.getImageCount(projectId)
                val newImages = uris.mapIndexed { index, uri ->
                    val file = File(dir, "${UUID.randomUUID()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                    ProjectImage(projectId = projectId, filePath = file.absolutePath, sortOrder = startOrder + index)
                }
                dao.insertImages(newImages)
            }
        }
    }
}