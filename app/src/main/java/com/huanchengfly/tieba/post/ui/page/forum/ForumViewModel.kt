package com.huanchengfly.tieba.post.ui.page.forum

import androidx.compose.runtime.Stable
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.utils.ForumSignStatus
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.models.CommonResponse
import com.huanchengfly.tieba.post.api.models.LikeForumResultBean
import com.huanchengfly.tieba.post.api.models.protos.frsPage.ForumInfo
import com.huanchengfly.tieba.post.api.models.protos.frsPage.SignInfo
import com.huanchengfly.tieba.post.api.models.protos.frsPage.SignUser
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorCode
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorMessage
import com.huanchengfly.tieba.post.arch.BaseViewModel
import com.huanchengfly.tieba.post.arch.ImmutableHolder
import com.huanchengfly.tieba.post.arch.PartialChange
import com.huanchengfly.tieba.post.arch.PartialChangeProducer
import com.huanchengfly.tieba.post.arch.UiEvent
import com.huanchengfly.tieba.post.arch.UiIntent
import com.huanchengfly.tieba.post.arch.UiState
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.repository.FrsPageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

@Stable
@HiltViewModel
class ForumViewModel @Inject constructor() :
    BaseViewModel<ForumUiIntent, ForumPartialChange, ForumUiState, ForumUiEvent>() {
    override fun createInitialState(): ForumUiState = ForumUiState()

    override fun createPartialChangeProducer(): PartialChangeProducer<ForumUiIntent, ForumPartialChange, ForumUiState> =
        ForumPartialChangeProducer

    override fun dispatchEvent(partialChange: ForumPartialChange): UiEvent? {
        return when (partialChange) {
            is ForumPartialChange.SignIn.Success -> ForumUiEvent.SignIn.Success(
                partialChange.signBonusPoint,
                partialChange.userSignRank
            )

            is ForumPartialChange.SignIn.Failure -> ForumUiEvent.SignIn.Failure(
                partialChange.error.getErrorCode(),
                partialChange.error.getErrorMessage()
            )

            is ForumPartialChange.Like.Success -> ForumUiEvent.Like.Success(partialChange.data.info.memberSum)
            is ForumPartialChange.Like.Failure -> ForumUiEvent.Like.Failure(
                partialChange.error.getErrorCode(),
                partialChange.error.getErrorMessage()
            )

            is ForumPartialChange.Unlike.Success -> ForumUiEvent.Unlike.Success
            is ForumPartialChange.Unlike.Failure -> ForumUiEvent.Unlike.Failure(
                partialChange.error.getErrorCode(),
                partialChange.error.getErrorMessage()
            )

            else -> null
        }
    }

    private object ForumPartialChangeProducer :
        PartialChangeProducer<ForumUiIntent, ForumPartialChange, ForumUiState> {
        @OptIn(ExperimentalCoroutinesApi::class)
        override fun toPartialChangeFlow(intentFlow: Flow<ForumUiIntent>): Flow<ForumPartialChange> =
            merge(
                intentFlow.filterIsInstance<ForumUiIntent.Load>()
                    .flatMapConcat { it.produceLoadPartialChange() },
                intentFlow.filterIsInstance<ForumUiIntent.SignIn>()
                    .flatMapConcat { it.produceLoadPartialChange() },
                intentFlow.filterIsInstance<ForumUiIntent.Like>()
                    .flatMapConcat { it.produceLoadPartialChange() },
                intentFlow.filterIsInstance<ForumUiIntent.Unlike>()
                    .flatMapConcat { it.produceLoadPartialChange() },
                intentFlow.filterIsInstance<ForumUiIntent.ToggleShowHeader>()
                    .flatMapConcat { it.produceLoadPartialChange() },
            )

        private fun ForumUiIntent.Load.produceLoadPartialChange() =
            FrsPageRepository.frsPage(forumName, 1, 1, sortType, null, true)
                .map {
                    if (it.data_?.forum != null) ForumPartialChange.Load.Success(
                        it.data_.forum,
                        it.data_.anti?.tbs
                    )
                    else ForumPartialChange.Load.Failure(NullPointerException("未知错误"))
                }
                .onStart { emit(ForumPartialChange.Load.Start) }
                .catch { emit(ForumPartialChange.Load.Failure(it)) }

        private fun ForumUiIntent.SignIn.produceLoadPartialChange() =
            flow<ForumPartialChange.SignIn> {
                val account = AccountUtil.getLoginInfo()?.uid ?: return@flow
                val result = TiebaApi.getInstance().signFlow(forumId.toString(), forumName, tbs).first()
                if (AccountUtil.getLoginInfo()?.uid != account) return@flow
                val info = result.userInfo
                if (info?.isSignIn != "1" && result.errorCode != "0") {
                    emit(ForumPartialChange.SignIn.Failure(IllegalStateException(result.errorMsg.orEmpty())))
                    return@flow
                }
                ForumSignStatus.confirm(App.INSTANCE, account, setOf(forumId.toString()))
                val levelUpScore = info?.levelUpScore?.toIntOrNull()
                val level = if (levelUpScore == null) null else info.allLevelInfo.orEmpty().lastOrNull {
                    it.score.toIntOrNull()?.let { score -> score < levelUpScore } == true
                }?.id?.toIntOrNull()
                emit(ForumPartialChange.SignIn.Success(
                    signBonusPoint = info?.signBonusPoint?.toIntOrNull() ?: 0,
                    levelUpScore = levelUpScore,
                    contSignNum = info?.contSignNum?.toIntOrNull(),
                    userSignRank = info?.userSignRank?.toIntOrNull() ?: 0,
                    level = level,
                    levelName = info?.levelName,
                ))
            }.catch { emit(ForumPartialChange.SignIn.Failure(it)) }

        private fun ForumUiIntent.Like.produceLoadPartialChange() =
            TiebaApi.getInstance().likeForumFlow("$forumId", forumName, tbs)
                .map<LikeForumResultBean, ForumPartialChange.Like> {
                    ForumPartialChange.Like.Success(it)
                }
                .catch { emit(ForumPartialChange.Like.Failure(it)) }

        private fun ForumUiIntent.Unlike.produceLoadPartialChange() =
            TiebaApi.getInstance().unlikeForumFlow("$forumId", forumName, tbs)
                .map<CommonResponse, ForumPartialChange.Unlike> {
                    ForumPartialChange.Unlike.Success
                }
                .catch { emit(ForumPartialChange.Unlike.Failure(it)) }

        private fun ForumUiIntent.ToggleShowHeader.produceLoadPartialChange() =
            flowOf(ForumPartialChange.ToggleShowHeader(showHeader))
    }
}

sealed interface ForumUiIntent : UiIntent {
    data class Load(
        val forumName: String,
        val sortType: Int = -1
    ) : ForumUiIntent

    data class SignIn(
        val forumId: Long,
        val forumName: String,
        val tbs: String
    ) : ForumUiIntent

    data class Like(
        val forumId: Long,
        val forumName: String,
        val tbs: String
    ) : ForumUiIntent

    data class Unlike(
        val forumId: Long,
        val forumName: String,
        val tbs: String
    ) : ForumUiIntent

    data class ToggleShowHeader(
        val showHeader: Boolean
    ) : ForumUiIntent
}

sealed interface ForumPartialChange : PartialChange<ForumUiState> {
    sealed class Load : ForumPartialChange {
        override fun reduce(oldState: ForumUiState): ForumUiState = when (this) {
            Start -> oldState.copy(isLoading = true, isError = false)
            is Success -> oldState.copy(
                isLoading = false,
                isError = false,
                forum = forum.wrapImmutable(),
                tbs = tbs
            )

            is Failure -> oldState.copy(isLoading = false, isError = true)
        }

        object Start : Load()

        data class Success(
            val forum: ForumInfo,
            val tbs: String?
        ) : Load()

        data class Failure(
            val error: Throwable
        ) : Load()
    }

    sealed class SignIn : ForumPartialChange {
        override fun reduce(oldState: ForumUiState): ForumUiState = when (this) {
            is Failure -> oldState
            is Success -> oldState.copy(
                forum = oldState.forum?.getImmutable {
                    copy(
                        user_level = level ?: user_level,
                        level_name = levelName ?: level_name,
                        cur_score = oldState.forum.get { cur_score } + signBonusPoint,
                        levelup_score = levelUpScore ?: levelup_score,
                        sign_in_info = (sign_in_info ?: SignInfo()).let { sign ->
                            sign.copy(user_info = (sign.user_info ?: SignUser()).let { user ->
                                user.copy(
                                    is_sign_in = 1,
                                    user_sign_rank = userSignRank.takeIf { it > 0 } ?: user.user_sign_rank,
                                    cont_sign_num = contSignNum ?: user.cont_sign_num,
                                )
                            })
                        }
                    )
                }
            )
        }

        data class Success(
            val signBonusPoint: Int,
            val levelUpScore: Int?,
            val contSignNum: Int?,
            val userSignRank: Int,
            val level: Int?,
            val levelName: String?,
        ) : SignIn()

        data class Failure(
            val error: Throwable
        ) : SignIn()
    }

    sealed class Like : ForumPartialChange {
        override fun reduce(oldState: ForumUiState): ForumUiState = when (this) {
            is Failure -> oldState
            is Success -> oldState.copy(
                forum = oldState.forum?.getImmutable {
                    copy(
                        is_like = 1,
                        cur_score = data.info.curScore.toInt(),
                        levelup_score = data.info.levelUpScore.toInt(),
                        user_level = data.info.levelId.toInt(),
                        level_name = data.info.levelName,
                        member_num = data.info.memberSum.toInt()
                    )
                }
            )
        }

        data class Success(val data: LikeForumResultBean) : Like()

        data class Failure(val error: Throwable) : Like()
    }

    sealed class Unlike : ForumPartialChange {
        override fun reduce(oldState: ForumUiState): ForumUiState = when (this) {
            is Failure -> oldState
            is Success -> oldState.copy(
                forum = oldState.forum?.getImmutable { copy(is_like = 0) }
            )
        }

        object Success : Unlike()

        data class Failure(val error: Throwable) : Unlike()
    }

    data class ToggleShowHeader(val showHeader: Boolean) : ForumPartialChange {
        override fun reduce(oldState: ForumUiState): ForumUiState =
            oldState.copy(showForumHeader = showHeader)
    }
}

data class ForumUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val forum: ImmutableHolder<ForumInfo>? = null,
    val tbs: String? = null,
    val showForumHeader: Boolean = true
) : UiState

sealed interface ForumUiEvent : UiEvent {
    sealed interface SignIn : ForumUiEvent {
        data class Success(
            val signBonusPoint: Int,
            val userSignRank: Int,
        ) : SignIn

        data class Failure(
            val errorCode: Int,
            val errorMsg: String,
        ) : SignIn
    }

    sealed interface Like : ForumUiEvent {
        data class Success(
            val memberSum: String
        ) : Like

        data class Failure(
            val errorCode: Int,
            val errorMsg: String,
        ) : Like
    }

    sealed interface Unlike : ForumUiEvent {
        object Success : Like

        data class Failure(
            val errorCode: Int,
            val errorMsg: String,
        ) : Like
    }
}