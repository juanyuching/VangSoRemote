# Vang Số Remote v1.2 — Sẵn sàng đóng gói APK

## Đóng gói `.apk` bằng GitHub Actions (Không cần cài Android Studio)
1. Tạo 1 repo mới trên GitHub (có thể để **Private**).
2. Giải nén file ZIP và đẩy **toàn bộ các file bên trong thư mục `VangSoRemote/`** lên thư mục gốc của repo (sao cho `settings.gradle.kts`, `build.gradle.kts`, `app/`, `gradle/`, `.github/workflows/build.yml` nằm ngay cấp ngoài cùng).
3. Vào tab **Actions** → chọn **Build VangSoRemote APK** → bấm **Run workflow** (hoặc tự chạy khi push nhánh `main`/`master`).
4. Sau 2–3 phút tải `VangSoRemote-debug-apk` ở mục **Artifacts**, giải nén lấy `app-debug.apk` cài lên điện thoại.

## Đóng gói trực tiếp bằng Android Studio
1. Mở Android Studio → **Open** → chọn thư mục `VangSoRemote`.
2. Đợi Gradle Sync xong → chọn **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
3. File xuất ra nằm tại `app/build/outputs/apk/debug/app-debug.apk`.
