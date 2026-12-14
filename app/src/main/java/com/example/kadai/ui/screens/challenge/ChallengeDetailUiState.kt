package com.example.kadai.ui.screens.challenge

import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.ReactionType

data class ChallengeGroupOption(
    val groupId: String,
    val name: String
)

data class ChallengeProofItem(
    val proofId: String,
    val authorName: String,
    val authorPhotoUrl: String?,
    val mediaType: MediaType,
    val mediaLocation: String,
    val submittedAtText: String,
    val positiveVotes: Int,
    val negativeVotes: Int,
    val userVote: Boolean?,
    val isOwn: Boolean,
    val isPending: Boolean,
    val isValid: Boolean,
    val reactions: Map<ReactionType, Int>,
    val myReactions: Set<ReactionType>
)

data class ChallengeDetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val actionError: String? = null,
    val dailyChallengeId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val publishedAt: Long = 0L,
    val closesAt: Long = 0L,
    val isOpen: Boolean = false,
    val alreadySubmitted: Boolean = false,
    val myProofId: String? = null,
    val groups: List<ChallengeGroupOption> = emptyList(),
    val primaryGroupId: String? = null,
    val participantsCount: Int = 0,
    val memberCount: Int = 0,
    val proofs: List<ChallengeProofItem> = emptyList()
)
