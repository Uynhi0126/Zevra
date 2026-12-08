# ZEVRA

ZEVRA là dự án học tập xây dựng nền tảng đặt lịch dịch vụ **Beauty** và đặt bàn **Food & Drink**. Khách hàng sử dụng ứng dụng Android để khám phá cơ sở kinh doanh, xem dịch vụ hoặc thực đơn, kiểm tra khung giờ trống và tạo lịch hẹn/đặt bàn. Portal web React/TypeScript phục vụ Admin, Provider và Staff.

> Trạng thái tài liệu: cập nhật ngày 08/12/2026. Đây là README tổng của dự án và được đặt tại thư mục gốc `Zevra/README.md`.

## Chức năng chính

### Backend

Backend MVP đã triển khai các nhóm chức năng:

- Đăng ký, đăng nhập JWT, lấy thông tin tài khoản hiện tại và phân quyền theo vai trò.
- Quản lý tài khoản, Admin cấp tài khoản Provider, Provider tạo tài khoản Staff.
- Quản lý cơ sở kinh doanh và quy trình gửi duyệt, phê duyệt, từ chối, tạm ngưng, khôi phục.
- Quản lý dịch vụ Beauty, nhân viên, phân công dịch vụ và giờ làm việc.
- Quản lý khu vực ăn uống, bàn và thực đơn xem trước.
- Kiểm tra tình trạng trống và sinh khung giờ cho Beauty và Food & Drink.
- Tạo, hủy, hoàn thành và quản lý vòng đời booking; đổi nhân viên/bàn, lịch sử booking và xử lý ngoại lệ của Admin.
- Đánh giá, yêu thích và truy vấn marketplace công khai.

### Android

Ứng dụng Android dành cho Customer. Phase 02D đã tích hợp xác thực thật với backend:

- Đăng ký, đăng nhập và gọi `GET /api/v1/auth/me`.
- Chỉ tài khoản `CUSTOMER` đang `ACTIVE` được vào ứng dụng.
- JWT được mã hóa bằng Android Keystore; request được bảo vệ tự động gắn Bearer token.
- Khi backend trả `401`, ứng dụng xóa phiên đăng nhập.
- Marketplace, availability, booking, review và favorite đã nối API thật; mock chỉ còn trong test, không còn trong production. Ứng dụng đã việt hóa mặc định vi-VN và đã nghiệm thu trực tiếp trên emulator Pixel_6_Pro song song Portal.

### Web

Portal React/TypeScript cho Admin/Provider/Staff đã triển khai tại `zevra_android/portal/`, nối API thật, xác minh vai trò qua `/auth/me`, token lưu trong `sessionStorage`, không dùng mock/`localStorage` cho dữ liệu chạy ứng dụng. Staff xem lịch của mình và hoàn thành booking đủ điều kiện tại `/staff`. Portal chạy cổng 5173 với Vite proxy `/api`; backend cần cấu hình `ZEVRA_CORS_ALLOWED_ORIGINS` gồm origin portal khi gọi khác origin. DB dự án hiện có business `ZEVRA Beauty Demo` được duyệt, 3 dịch vụ demo và 3 Staff demo để trình diễn; đây không phải đối tác thật. Seed 16 địa điểm OpenStreetMap thật ở trạng thái APPROVED/active/demo, mặc định tắt và chỉ bật bằng `ZEVRA_SEED_OSM_DEMO_ENABLED=true`; các địa điểm OSM mới hiển thị trên marketplace, chưa đủ dữ liệu để đặt lịch/bàn.

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Android | Kotlin, Jetpack Compose, Material 3, Hilt, Retrofit, OkHttp, Room, DataStore |
| Backend | Kotlin, Spring Boot 3.4.5, Spring Security, JWT, BCrypt |
| Cơ sở dữ liệu | SQLite, Flyway |
| Build | Gradle Wrapper 8.9, Kotlin DSL |
| Web | React, TypeScript, Vite |
| API | REST, JSON |

Flyway quản lý migration cơ sở dữ liệu; migration đã phát hành không được sửa trực tiếp.

## Cấu trúc thư mục

```text
Zevra/
├── README.md
└── zevra_android/
    ├── settings.gradle.kts
    ├── build.gradle.kts
    ├── gradlew.bat
    ├── app/
    │   ├── build.gradle.kts
    │   └── src/
    │       ├── main/
    │       ├── debug/
    │       └── test/
    ├── portal/
    │   ├── package.json
    │   ├── vite.config.ts
    │   └── src/
    └── server/
        ├── build.gradle.kts
        ├── data/
        └── src/
            ├── main/
            └── test/
```

`settings.gradle.kts` ở thư mục `zevra_android/` cần khai báo cả hai module:

```kotlin
include(":app", ":server")
```

## Yêu cầu môi trường

- Windows với Windows PowerShell 5.1 hoặc PowerShell mới hơn.
- **JDK 21** để chạy Gradle daemon (mã nguồn backend và Android biên dịch với Java/Kotlin target 17).
- **Android Studio** và **Android SDK 35** (kèm Android SDK Platform-Tools `adb`) để chạy ứng dụng Android.
- **Node.js 20+** và **npm** để chạy Web Portal (`zevra_android/portal/`).
- Gradle Wrapper đi kèm dự án; không cần cài Gradle riêng.

## Hướng dẫn khởi chạy

Khởi chạy theo thứ tự: **1. Backend → 2. Web Portal (tùy chọn) → 3. Ứng dụng Android**.

Tất cả các lệnh PowerShell dưới đây giả định đang mở tại thư mục gốc của dự án (nơi chứa file `README.md`) và tương thích Windows PowerShell 5.1.

### 1. Chạy Backend (Spring Boot)

Mở một cửa sổ PowerShell, sinh `ZEVRA_JWT_SECRET` cho phiên làm việc hiện tại và khởi động server:

```powershell
Set-Location -LiteralPath '.\zevra_android'

$bytes = New-Object byte[] 48
$rng = New-Object Security.Cryptography.RNGCryptoServiceProvider
$rng.GetBytes($bytes)
$env:ZEVRA_JWT_SECRET = [Convert]::ToBase64String($bytes)
$rng.Dispose()

# Tùy chọn: cho phép Web Portal gọi API khi chạy khác origin
$env:ZEVRA_CORS_ALLOWED_ORIGINS = 'http://127.0.0.1:5173,http://localhost:5173'

# Tùy chọn: chỉ cần đặt lần đầu nếu chưa có tài khoản Admin trong DB
# $env:ZEVRA_ADMIN_EMAIL = 'admin@example.com'
# $env:ZEVRA_ADMIN_PASSWORD = '<mat-khau-toi-thieu-8-ky-tu>'

.\gradlew.bat :server:bootRun
```

> Giữ nguyên cửa sổ PowerShell này trong suốt quá trình chạy app/portal. Không ghi secret hoặc mật khẩu thật vào source code hay commit lên Git.

Mặc định server lắng nghe tại `http://127.0.0.1:8080/`. Kiểm tra server đã sẵn sàng bằng một cửa sổ PowerShell khác:

```powershell
Invoke-RestMethod http://127.0.0.1:8080/api/v1/health
```

Kết quả mong đợi trả về JSON có `"status": "UP"`.

#### Biến môi trường backend

| Biến | Bắt buộc | Mặc định | Ý nghĩa |
|---|---:|---|---|
| `ZEVRA_JWT_SECRET` | Có | Không có | Secret ký JWT, dạng Base64 và giải mã được ít nhất 32 byte |
| `ZEVRA_BIND_ADDRESS` | Không | `127.0.0.1` | Địa chỉ server lắng nghe (đặt `0.0.0.0` nếu cần truy cập qua mạng LAN) |
| `PORT` | Không | `8080` | Cổng HTTP |
| `ZEVRA_DB_PATH` | Không | `./data/zevra.db` | Đường dẫn file SQLite, tính từ thư mục `server/` |
| `ZEVRA_JWT_TTL_SECONDS` | Không | `3600` | Thời gian sống của JWT, tính bằng giây |
| `ZEVRA_ADMIN_EMAIL` | Không | Trống | Email Admin khởi tạo ban đầu |
| `ZEVRA_ADMIN_PASSWORD` | Không | Trống | Mật khẩu Admin khởi tạo ban đầu |
| `ZEVRA_ADMIN_FULL_NAME` | Không | `ZEVRA Admin` | Tên Admin khởi tạo ban đầu |
| `ZEVRA_CORS_ALLOWED_ORIGINS` | Không | Rỗng | Danh sách origin Portal được phép gọi API (phân tách bằng dấu phẩy) |
| `ZEVRA_SEED_OSM_DEMO_ENABLED` | Không | `false` | Bật seed 16 địa điểm OSM demo |

Admin khởi tạo chỉ được tạo khi hệ thống chưa có tài khoản Admin.

### 2. Chạy Web Portal (Admin / Provider / Staff)

Mở một cửa sổ PowerShell mới, cài dependencies (chỉ cần chạy lần đầu hoặc khi `package-lock.json` thay đổi) và khởi động Vite dev server:

```powershell
Set-Location -LiteralPath '.\zevra_android\portal'
npm.cmd ci
npm.cmd run dev -- --host 127.0.0.1
```

Truy cập Portal trên trình duyệt tại:

```text
http://127.0.0.1:5173/
```

Mặc định `vite.config.ts` đã cấu hình proxy `/api` về `http://127.0.0.1:8080` (có thể tùy chỉnh bằng file `.env` theo mẫu `zevra_android/portal/.env.example`).

### 3. Chạy ứng dụng Android

Đảm bảo **Backend đang chạy** ở bước 1 trước khi mở ứng dụng.

#### Cách A — Chạy trên Android Studio Emulator (AVD)

1. Mở thư mục `zevra_android/` bằng Android Studio và chờ Gradle đồng bộ.
2. Chọn Android Emulator (ví dụ `Pixel_6_Pro`) và bấm **Run** module `app`.
3. Bản debug mặc định gọi `http://10.0.2.2:8080/`, tự động định tuyến về `127.0.0.1:8080` của máy host trên AVD.

Build APK debug bằng dòng lệnh:

```powershell
Set-Location -LiteralPath '.\zevra_android'
.\gradlew.bat :app:assembleDebug
```

#### Cách B — Chạy trên LDPlayer, trình giả lập bên thứ ba hoặc điện thoại thật (qua ADB)

Các trình giả lập bên thứ ba (như LDPlayer) hoặc điện thoại thật cắm cáp USB thường **không** định tuyến `10.0.2.2` về `127.0.0.1` của Windows. Cách ổn định nhất (không phụ thuộc Windows Firewall và không cần sửa code):

1. Mở cửa sổ PowerShell mới và chuyển tiếp cổng `8080` qua `adb reverse`:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080
```

2. Cài bản debug trỏ về `http://127.0.0.1:8080/` (địa chỉ `127.0.0.1` đã được cho phép sẵn trong `app/src/debug/res/xml/network_security_config.xml`):

```powershell
Set-Location -LiteralPath '.\zevra_android'
.\gradlew.bat :app:installDebug '-PzevraApiBaseUrl=http://127.0.0.1:8080/'
```

3. Mở app **Zevra** trên thiết bị/giả lập và đăng ký hoặc đăng nhập.

> **Lưu ý:**
> - Mỗi lần tắt/mở lại LDPlayer hoặc rút/cắm lại cáp USB, cần chạy lại lệnh `adb reverse tcp:8080 tcp:8080`.
> - Để kiểm tra kết nối từ thiết bị/giả lập, mở Chrome trên thiết bị đó và truy cập `http://127.0.0.1:8080/api/v1/health` (với Cách B) hoặc `http://10.0.2.2:8080/api/v1/health` (với Cách A). Nếu trả về JSON `{"status":"UP",...}` là kết nối đã thông.
> - Nếu muốn dùng IP LAN trên điện thoại thật mà không qua USB, cần đặt `$env:ZEVRA_BIND_ADDRESS = '0.0.0.0'`, mở cổng `8080` trên Windows Firewall, truyền `-PzevraApiBaseUrl=http://<IP_LAN>:8080/` và bổ sung `<IP_LAN>` vào `app/src/debug/res/xml/network_security_config.xml`.
> - Bản release hiện dùng `https://api.zevra.vn/` làm địa chỉ mẫu; phải thay bằng domain thật và dùng HTTPS trước khi phát hành.

## Kiểm thử

Dự án hiện có **85 test tự động** theo báo cáo kiểm chứng local ngày 07/12/2026:

- Backend: 24 test.
- Android: 49 test.
- Portal: 12 test.

Chạy toàn bộ test Backend & Android từ thư mục `zevra_android/`:

```powershell
Set-Location -LiteralPath '.\zevra_android'
.\gradlew.bat :server:test :app:testDebugUnitTest
```

Chạy riêng từng phần:

```powershell
.\gradlew.bat :server:test
.\gradlew.bat :server:bootJar
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

Kiểm thử & build Portal từ thư mục `zevra_android/portal/`:

```powershell
Set-Location -LiteralPath '.\zevra_android\portal'
npm.cmd ci
npm.cmd test
npm.cmd run lint
npm.cmd run build
```

Kết quả kiểm chứng đã ghi nhận ngày 07/12/2026:

- Backend: 24/24 test pass và `bootJar` thành công.
- Android: 49/49 unit test pass và `assembleDebug` thành công.
- Portal: 12/12 test pass, lint 0 warnings/0 errors và build thành công.
- Nghiệm thu trực tiếp trên emulator Pixel_6_Pro song song Admin/Provider/Staff Portal đã đạt cho đặt/hủy/đổi nhân viên/hoàn thành, review/favorite, việt hóa và seed OSM 16 địa điểm.

## API

Các endpoint xác thực chính:

```text
POST /api/v1/auth/register
POST /api/v1/auth/login
GET  /api/v1/auth/me
GET  /api/v1/health
```

## Giới hạn hiện tại

- Tên danh mục backend như Hair Salon, Restaurant và Cafe vẫn hiển thị tiếng Anh.
- Seed OSM là business demo chưa phải đối tác, mới hiển thị trên marketplace và chưa đủ dữ liệu để đặt lịch/bàn; API marketplace chưa trả `isDemo`/`dataSource`.
- Business và Staff demo trong DB dự án chỉ phục vụ học tập/trình diễn, không phải đối tác hoặc nhân viên thật.
- Chưa có refresh token, thu hồi token phía server, đặt lại mật khẩu, đổi mật khẩu, xác minh email hoặc API cập nhật hồ sơ hoàn chỉnh.
- SQLite và giới hạn tần suất đăng nhập trong bộ nhớ phù hợp với triển khai một instance phục vụ học tập/demo, chưa phù hợp để mở rộng nhiều instance.
- Ảnh hiện chủ yếu được lưu dưới dạng URL metadata.
- Môi trường production bắt buộc dùng HTTPS và secret riêng, không dùng secret của môi trường local.

## Hướng phát triển tiếp theo

1. Bổ sung `isDemo`/`dataSource` vào API marketplace.
2. Việt hóa tên danh mục backend.
3. Bổ sung dữ liệu catalog demo nếu muốn đặt lịch/bàn trên địa điểm OSM.
4. Bổ sung refresh token, đặt lại mật khẩu, xác minh email và cập nhật hồ sơ.
