package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.StatusPost
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.StatusRepository
import com.example.util.VideoEmbedParser
import com.example.util.VideoParseResult
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StatusViewModel(
    application: Application,
    private val uid: String
) : AndroidViewModel(application) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        application.getString(R.string.firestore_database_id)
    )
    private val statusRepository = StatusRepository(db)

    val postsState: StateFlow<UiState<List<StatusPost>>> = statusRepository.observePublicPosts()
        .map<List<StatusPost>, UiState<List<StatusPost>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat Beranda Status."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    fun publishStatus(
        profile: UserProfile,
        textInput: String,
        videoUrlInput: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (_isPublishing.value) return
        val candidateVideoRaw = videoUrlInput.trim().ifEmpty {
            VideoEmbedParser.extractFirstHttpUrl(textInput).orEmpty()
        }

        val parsedVideo = if (candidateVideoRaw.isNotEmpty()) {
            when (val parsed = VideoEmbedParser.parseVideoUrl(candidateVideoRaw)) {
                is VideoParseResult.Valid -> parsed.embed
                is VideoParseResult.Invalid -> {
                    onResult(Result.failure(IllegalArgumentException(parsed.errorMessage)))
                    return
                }
                VideoParseResult.Empty -> null
            }
        } else null

        if (textInput.trim().isEmpty() && parsedVideo == null) {
            onResult(Result.failure(IllegalArgumentException("Tulis status atau tempel tautan video terlebih dahulu.")))
            return
        }

        viewModelScope.launch {
            _isPublishing.value = true
            try {
                val res = statusRepository.createStatusPost(profile, textInput, parsedVideo)
                onResult(res)
            } finally {
                _isPublishing.value = false
            }
        }
    }

    fun deletePost(postId: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onResult(statusRepository.deleteStatusPost(postId))
        }
    }
}
