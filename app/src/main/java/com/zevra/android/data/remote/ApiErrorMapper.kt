package com.zevra.android.data.remote

import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

class ApiException(
    val httpCode: Int? = null,
    val errorCode: String? = null,
    override val message: String,
    val fieldErrors: Map<String, String> = emptyMap()
) : IllegalStateException(message)

@Singleton
class ApiErrorMapper @Inject constructor(
    private val gson: Gson
) {
    fun map(error: Throwable, fallback: String): ApiException {
        if (error is ApiException) return error
        return when (error) {
            is HttpException -> {
                val httpCode = error.code()
                val apiError = runCatching {
                    error.response()?.errorBody()?.string()?.let { body ->
                        gson.fromJson(body, ApiErrorResponseDto::class.java)?.error
                    }
                }.getOrNull()

                val fieldErrors = apiError?.fieldErrors.orEmpty()
                val errorCode = apiError?.code
                val localizedMessage = localizeError(
                    httpCode = httpCode,
                    code = errorCode,
                    serverMessage = apiError?.message,
                    fieldErrors = fieldErrors,
                    fallback = fallback
                )

                ApiException(
                    httpCode = httpCode,
                    errorCode = errorCode,
                    message = localizedMessage,
                    fieldErrors = fieldErrors
                )
            }
            is IOException -> ApiException(
                httpCode = null,
                errorCode = "NETWORK_ERROR",
                message = "Không thể kết nối đến máy chủ Zevra. Vui lòng kiểm tra mạng và thử lại."
            )
            else -> ApiException(
                httpCode = null,
                errorCode = null,
                message = error.message?.takeIf { it.isNotBlank() } ?: fallback
            )
        }
    }

    private fun localizeError(
        httpCode: Int,
        code: String?,
        serverMessage: String?,
        fieldErrors: Map<String, String>,
        fallback: String
    ): String {
        if (httpCode == 401 || code == "MISSING_TOKEN" || code == "INVALID_TOKEN") {
            return "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
        }
        if (httpCode == 403 || code == "ACCESS_DENIED") {
            return "Bạn không có quyền thực hiện thao tác này."
        }
        return when (code) {
            "INVALID_CREDENTIALS" -> "Email hoặc mật khẩu không chính xác."
            "EMAIL_ALREADY_EXISTS" -> "Email này đã được đăng ký tài khoản."
            "VALIDATION_ERROR" -> fieldErrors.values.firstOrNull()?.let(::localizeValidationDetail)
                ?: serverMessage?.let(::localizeValidationDetail)
                ?: "Thông tin nhập vào chưa hợp lệ. Vui lòng kiểm tra lại."
            "NOT_FOUND" -> "Không tìm thấy dữ liệu yêu cầu."
            "STAFF_UNAVAILABLE" -> "Nhân viên đã có lịch hoặc không làm việc trong khung giờ này. Vui lòng chọn khung giờ khác."
            "STAFF_NOT_QUALIFIED" -> "Nhân viên được chọn chưa phụ trách đủ các dịch vụ bạn đã chọn."
            "TABLE_UNAVAILABLE" -> "Không còn bàn trống phù hợp trong khung giờ này. Vui lòng chọn khung giờ hoặc khu vực khác."
            "BUSINESS_CLOSED" -> "Cơ sở không mở cửa trong khung giờ này."
            "RESOURCE_INACTIVE" -> "Dịch vụ, nhân viên hoặc khu vực này hiện tạm ngưng phục vụ."
            "INVALID_BOOKING_TIME" -> "Thời gian đặt lịch phải ở tương lai và rơi vào mốc 00 hoặc 30 phút."
            "BOOKING_HORIZON_EXCEEDED" -> "Chỉ có thể đặt lịch trước tối đa 30 ngày."
            "CANCELLATION_WINDOW" -> "Chỉ có thể hủy lịch trước giờ hẹn ít nhất 2 tiếng."
            "INVALID_STATE" -> "Trạng thái lịch hẹn hiện tại không cho phép thực hiện thao tác này."
            "REVIEW_NOT_ELIGIBLE" -> "Chỉ có thể đánh giá các lịch hẹn đã hoàn thành."
            "DUPLICATE_RESOURCE" -> "Thao tác này đã được thực hiện trước đó."
            "DOMAIN_MISMATCH" -> "Loại hình đặt lịch không khớp với cơ sở này."
            else -> if (httpCode == 404) {
                "Không tìm thấy dữ liệu yêu cầu."
            } else {
                fallback
            }
        }
    }

    private fun localizeValidationDetail(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.contains("rating") || lower.contains("greater than or equal to 1") || lower.contains("less than or equal to 5") ->
                "Vui lòng chọn số sao đánh giá từ 1 đến 5."
            lower.contains("comment") || lower.contains("size must be between") ->
                "Nội dung nhập vào vượt quá độ dài cho phép."
            lower.contains("partysize") || lower.contains("party") ->
                "Số lượng khách không hợp lệ."
            lower.contains("serviceids") || lower.contains("at least one service") ->
                "Vui lòng chọn ít nhất một dịch vụ."
            lower.contains("startat") ->
                "Thời gian bắt đầu không hợp lệ."
            else -> raw
        }
    }
}
