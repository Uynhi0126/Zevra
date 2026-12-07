package com.zevra.android.presentation.bookings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingHistoryEvent
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BookingRepository
import com.zevra.android.domain.repository.ReviewRepository
import com.zevra.android.domain.usecase.CancellationEligibility
import com.zevra.android.domain.usecase.CheckBookingCancellationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BookingsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val selectedTab: BookingStatus = BookingStatus.CONFIRMED,
    val allBookings: List<Booking> = emptyList(),
    val reviewedBookingIds: Set<String> = emptySet(),
    val selectedBooking: Booking? = null,
    val isDetailLoading: Boolean = false,
    val detailErrorMessage: String? = null,
    val cancellationEvent: BookingHistoryEvent? = null,
    val isHistoryLoading: Boolean = false,
    val historyErrorMessage: String? = null,
    val cancellationEligibility: CancellationEligibility = CancellationEligibility.Eligible,
    val isActionInProgress: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val upcomingBookings: List<Booking>
        get() = allBookings.filter { it.status == BookingStatus.CONFIRMED }
    val historyBookings: List<Booking>
        get() = allBookings.filter { it.status == BookingStatus.COMPLETED }
    val cancelledBookings: List<Booking>
        get() = allBookings.filter { it.status == BookingStatus.CANCELLED }

    val visibleBookings: List<Booking>
        get() = when (selectedTab) {
            BookingStatus.CONFIRMED -> upcomingBookings
            BookingStatus.COMPLETED -> historyBookings
            BookingStatus.CANCELLED -> cancelledBookings
        }
}

@HiltViewModel
class BookingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val bookingRepository: BookingRepository,
    private val reviewRepository: ReviewRepository,
    private val checkBookingCancellationUseCase: CheckBookingCancellationUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookingsUiState())
    val uiState: StateFlow<BookingsUiState> = _uiState.asStateFlow()

    init {
        observeAuthAndRefresh()
        observeBookingUpdates()
        observeSubmittedReviews()
    }

    private fun observeAuthAndRefresh() {
        viewModelScope.launch {
            authRepository.currentUser
                .map { it?.id }
                .distinctUntilChanged()
                .collect { userId ->
                    if (userId == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                allBookings = emptyList(),
                                selectedBooking = null,
                                errorMessage = null
                            )
                        }
                    } else {
                        loadBookings(isRefresh = false)
                    }
                }
        }
    }

    private fun observeBookingUpdates() {
        viewModelScope.launch {
            bookingRepository.bookingUpdates.collect {
                loadBookings(isRefresh = true)
            }
        }
    }

    private fun observeSubmittedReviews() {
        viewModelScope.launch {
            reviewRepository.observeReviewsByCurrentUser().collect { reviews ->
                _uiState.update { state ->
                    state.copy(reviewedBookingIds = state.reviewedBookingIds + reviews.map { it.bookingId })
                }
            }
        }
    }

    fun refresh() {
        loadBookings(isRefresh = true)
    }

    fun retry() {
        loadBookings(isRefresh = false)
    }

    private fun loadBookings(isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true, errorMessage = null)
                else it.copy(isLoading = true, errorMessage = null)
            }
            bookingRepository.getMyBookings(page = 0, size = 100)
                .onSuccess { page ->
                    val bookings = page.items
                    _uiState.update { state ->
                        val updatedSelected = state.selectedBooking?.let { current ->
                            bookings.firstOrNull { it.id == current.id } ?: current
                        }
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            allBookings = bookings,
                            selectedBooking = updatedSelected,
                            cancellationEligibility = updatedSelected?.let {
                                checkBookingCancellationUseCase(it)
                            } ?: state.cancellationEligibility,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.message ?: "Không thể tải danh sách lịch hẹn."
                        )
                    }
                }
        }
    }

    fun selectTab(status: BookingStatus) {
        _uiState.update { it.copy(selectedTab = status, feedbackMessage = null, errorMessage = null) }
    }

    fun loadBookingDetails(bookingId: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDetailLoading = true,
                    detailErrorMessage = null,
                    errorMessage = null,
                    cancellationEvent = null,
                    isHistoryLoading = false,
                    historyErrorMessage = null
                )
            }
            bookingRepository.getBookingById(bookingId)
                .onSuccess { booking ->
                    val eligibility = checkBookingCancellationUseCase(booking)
                    _uiState.update {
                        it.copy(
                            isDetailLoading = false,
                            selectedBooking = booking,
                            cancellationEligibility = eligibility,
                            detailErrorMessage = null
                        )
                    }
                    if (booking.status == BookingStatus.CANCELLED) {
                        loadCancellationHistory(booking.id)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isDetailLoading = false,
                            selectedBooking = null,
                            detailErrorMessage = err.message ?: "Không tìm thấy thông tin lịch hẹn."
                        )
                    }
                }
        }
    }

    fun retryCancellationHistory(bookingId: String) {
        loadCancellationHistory(bookingId)
    }

    private fun loadCancellationHistory(bookingId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isHistoryLoading = true, historyErrorMessage = null) }
            bookingRepository.getBookingHistory(bookingId)
                .onSuccess { events ->
                    val cancelEvent = events.lastOrNull {
                        it.newStatus.equals("CANCELLED", ignoreCase = true)
                    }
                    _uiState.update {
                        it.copy(
                            isHistoryLoading = false,
                            cancellationEvent = cancelEvent,
                            historyErrorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isHistoryLoading = false,
                            cancellationEvent = null,
                            historyErrorMessage = err.message ?: "Không thể tải thông tin lý do hủy lịch."
                        )
                    }
                }
        }
    }

    fun checkCancellationEligibility(booking: Booking): CancellationEligibility {
        return checkBookingCancellationUseCase(booking)
    }

    fun cancelBooking(bookingId: String, onSuccess: (() -> Unit)? = null) {
        if (_uiState.value.isActionInProgress) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInProgress = true, errorMessage = null, feedbackMessage = null) }
            bookingRepository.cancelBooking(bookingId)
                .onSuccess { cancelled ->
                    _uiState.update { state ->
                        val updatedList = state.allBookings.map {
                            if (it.id == cancelled.id) cancelled else it
                        }
                        state.copy(
                            isActionInProgress = false,
                            allBookings = updatedList,
                            selectedBooking = if (state.selectedBooking?.id == cancelled.id) cancelled else state.selectedBooking,
                            cancellationEligibility = checkBookingCancellationUseCase(cancelled),
                            feedbackMessage = "Đã hủy lịch hẹn ${cancelled.bookingCode}."
                        )
                    }
                    if (_uiState.value.selectedBooking?.id == cancelled.id) {
                        loadCancellationHistory(cancelled.id)
                    }
                    onSuccess?.invoke()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isActionInProgress = false,
                            errorMessage = err.message ?: "Không thể hủy lịch hẹn."
                        )
                    }
                }
        }
    }

    fun submitReviewForBooking(booking: Booking, rating: Double, comment: String) {
        if (_uiState.value.isActionInProgress) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInProgress = true, errorMessage = null, feedbackMessage = null) }
            reviewRepository.submitReview(
                bookingId = booking.id,
                businessId = booking.businessId,
                businessName = booking.businessName,
                rating = rating,
                comment = comment
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isActionInProgress = false,
                        reviewedBookingIds = it.reviewedBookingIds + booking.id,
                        feedbackMessage = "Cảm ơn bạn đã đánh giá ${booking.businessName}."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionInProgress = false,
                        errorMessage = err.message ?: "Không thể gửi đánh giá."
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }
}
