# 🎧 Latte — Mạng Xã Hội Âm Nhạc, Nhắn Tin & Kết Nối Đồng Bộ (Native Android)

Dự án ứng dụng di động **Native Android 100% Kotlin & Jetpack Compose** được thiết kế chuẩn phong cách **Google Material 3 Expressive (Material You)** với chuyển động vật lý lò xo (`Spring Physics`), hỗ trợ **Dynamic Color** theo hình nền Android 12+ và tích hợp trình phát **YouTube / YouTube Music đồng bộ thời gian thực**.

---

## ✨ Tính năng chi tiết

### 1. Đăng nhập tài khoản Google (Gmail)
- Sử dụng chuẩn xác thực mới nhất của Google trên Android: **Android Credential Manager API (`androidx.credentials`) + Google ID Token + Firebase Auth**.
- Tích hợp sẵn **Chế độ trải nghiệm nhanh Gmail** giúp chạy thử toàn bộ tính năng và animation ngay sau khi biên dịch mà chưa cần gắn `google-services.json`.

### 2. Bảng tin (Feed)
- **Đăng đa định dạng**: Chỉ đăng bài viết chữ, chỉ đăng ảnh (hỗ trợ chọn nhiều ảnh cùng lúc với Android Photo Picker), hoặc đăng bài viết kèm album ảnh + đính kèm bài hát từ link YouTube / YouTube Music.
- **3 nút tương tác bên dưới mỗi bài viết**:
  - ❤️ **Yêu thích**: Hiệu ứng tim nảy đàn hồi (`Spring.DampingRatioHighBouncy`) và chuyển màu mượt mà.
  - 💬 **Bình luận**: Mở `ModalBottomSheet` xem và gửi bình luận tức thì.
  - 🔗 **Chia sẻ**: Gửi nhanh bài viết & nhạc vào cuộc **Trò chuyện** nội bộ hoặc chia sẻ qua **Android System ShareSheet**.

### 3. Trò chuyện & Nghe nhạc chung đồng bộ thời gian (Chat & Sync)
- Giao diện lấy cảm hứng từ **Google Messages** với thanh tìm kiếm viên thuốc, chấm trạng thái Online và bong bóng hội thoại bo góc thông minh.
- **Đa phương tiện đầy đủ**:
  - Nhắn tin văn bản + nhấn giữ thả biểu cảm (`❤️ 😂 😮 🥹 🔥 🎧`).
  - **Gửi Ảnh** & **Gửi Video** (phát trực tiếp trong khung chat bằng **AndroidX Media3 ExoPlayer**).
  - **Gửi Sticker**: Bộ nhãn dán cảm xúc pastel phong cách Google.
  - **Gửi Ảnh GIF**: Tích hợp kho GIF động tìm kiếm nhanh & dán link `.gif` tùy chọn (giải mã mượt bằng `coil-gif`).
- **Nghe nhạc chung đồng bộ thời gian**:
  - Hỗ trợ mọi định dạng link từ **YouTube** (`youtube.com/watch?v=...`, `youtu.be/...`) và **YouTube Music** (`music.youtube.com/watch?v=...`).
  - Tự động lấy Tên bài hát, Nghệ sĩ và Ảnh bìa HD qua giao thức **YouTube oEmbed** (không tốn quota API).
  - Thuật toán bù độ trễ đồng hồ mạng (`expectedPositionNow` kết hợp `.info/serverTimeOffset`), tự động `seekTo` đồng bộ và hỗ trợ Hàng chờ phát chung (Shared Queue).

### 4. Kết nối — Ô nghe nhạc với người lạ (Lưới 2 cột dọc)
- Sắp xếp theo dạng **ô lưới 2 cột dọc (`LazyVerticalGrid(GridCells.Fixed(2))`)**.
- Mỗi **Ô nghe nhạc** là một khung bo góc nhỏ (`24.dp`) hiển thị:
  - **Avatar của người mời nghe nhạc** ghép đôi cùng **Avatar Bí Ẩn (`?` vòng tròn nét đứt phát sáng nhịp thở)** khi chưa có ai bấm vào.
  - Ngay khi có người bấm vào nghe cùng, **Avatar Bí Ẩn tự động biến hình (`AnimatedContent` Spring Morph) thành Avatar của người nghe cùng**.
- Bên trong phòng Ô nghe nhạc: Nghe nhạc YouTube / YT Music đồng bộ, đổi bài trực tiếp, thả cảm xúc bay, chat làm quen và nút **Nhắn tin riêng** chuyển thẳng sang tab Trò chuyện.

### 5. Các tính năng mở rộng được bổ sung thêm
- **Global Persistent Synced Mini-Player**: Thanh trình phát nổi xuyên suốt cả 3 tab (vừa lướt Bảng tin vừa nghe nhạc chung không bị ngắt kết nối, có thể mở rộng xem MV).
- **Material You Dynamic Theme Engine**: Bật/tắt màu động theo hình nền điện thoại Pixel/Android và chuyển đổi Sáng / Tối / Hệ thống trong trang Hồ sơ Gmail.
- **GitHub Actions Auto-APK CI/CD**: Tự động biên dịch ra file cài đặt `app-debug.apk` ngay trên đám mây của GitHub mỗi khi bạn `git push` từ **Termux**!

---

## 📂 Cấu trúc thư mục dự án

```text
Latte-Android/
├── .github/workflows/
│   └── build-apk.yml              # Tự động build file .apk trên GitHub sau khi push từ Termux
├── app/
│   ├── build.gradle.kts           # Cấu hình Jetpack Compose, Material 3, Media3, Coil, Firebase
│   ├── google-services.json.template
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/google/samples/latte/
│       │   ├── LatteApp.kt     # Khởi tạo Coil GIF/Video & Firebase
│       │   ├── MainActivity.kt    # Khung Navigation Material 3 & Global Mini-Player
│       │   ├── data/              # AuthRepository, LatteRepository, MediaCatalog
│       │   ├── model/             # Models (FeedPost, ChatMessage, ListeningBox, SyncPlaybackState)
│       │   ├── ui/
│       │   │   ├── components/    # PairedMusicBoxAvatars (Mystery ?), GlobalSyncedMusicBar, ExoPlayer
│       │   │   ├── screens/       # AuthScreen, FeedScreen, ChatScreen, ConnectScreen, ProfileSheet
│       │   │   └── theme/         # LatteTheme (Material You + Google Spring Physics)
│       │   ├── util/              # YouTubeLinkParser (YT & YT Music oEmbed), TimeFormatters
│       │   └── viewmodel/         # MainViewModel
│       └── res/                   # Icons, Themes, Strings
├── gradle/
│   ├── libs.versions.toml         # Quản lý phiên bản thư viện tập trung (Version Catalog)
│   └── wrapper/gradle-wrapper.properties
├── build.gradle.kts
├── settings.gradle.kts
├── FIREBASE_SETUP.md              # Hướng dẫn gắn Firebase & Google Gmail Client ID
└── push_termux.sh                 # Script tự động đẩy code lên GitHub bằng Termux
```

---

## 📱 Hướng dẫn đẩy dự án lên GitHub bằng Termux

1. Cấp quyền bộ nhớ cho Termux (nếu file `.zip` nằm trong thư mục `Download`):
   ```bash
   termux-setup-storage
   pkg update -y && pkg install -y git unzip
   ```
2. Giải nén file dự án vào thư mục làm việc của Termux:
   ```bash
   cd ~
   unzip ~/storage/downloads/Latte-Android-SocialMusic-v3.zip
   cd Latte-Android
   ```
3. Chạy script đẩy tự động lên GitHub (hoặc dùng lệnh `git` thủ công):
   ```bash
   chmod +x push_termux.sh
   ./push_termux.sh
   ```
   *(Lưu ý: Tạo sẵn một Repository trống trên GitHub và chuẩn bị **Personal Access Token (classic)** có quyền `repo` + `workflow` để dán vào khi Git yêu cầu mật khẩu).*
4. **Lấy file `.apk` cài thẳng lên máy Android**:
   - Sau khi `git push` xong, mở Repository của bạn trên trình duyệt -> bấm vào tab **Actions**.
   - Chọn workflow **Build Latte Android APK** -> kéo xuống mục **Artifacts** để tải `Latte-Debug-APK` về cài đặt!
