# Hướng dẫn kích hoạt Đăng nhập Google Gmail thật & Đồng bộ đám mây Firebase

Ứng dụng **Latte** được thiết kế theo kiến trúc **Hybrid Cloud**:
- **Chạy ngay lập tức (Zero-config)**: Ngay khi mở app hoặc build APK trên GitHub Actions mà chưa thêm key, bạn có thể bấm **"Chế độ trải nghiệm nhanh Gmail"** để dùng thử toàn bộ giao diện Material 3, Animation lò xo, Bảng tin, Chat GIF/Sticker/Video, trình phát YouTube/YT Music nhúng và Ô nghe nhạc 2 cột.
- **Kích hoạt Google Gmail Sign-In thật + Đồng bộ nhiều thiết bị**:

### Bước 1: Tạo Project trên Firebase Console
1. Truy cập [Firebase Console](https://console.firebase.google.com/) -> **Add project** (`Latte`).
2. Chọn **Add Android App** với package name:
   ```
   com.google.samples.latte
   ```
3. Lấy mã **SHA-1** của keystore (hoặc từ GitHub Actions / máy tính chạy `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android`) và điền vào phần **SHA certificate fingerprints** (bắt buộc để Google Sign-In hoạt động).

### Bước 2: Bật Đăng nhập Google (Gmail)
1. Vào **Build -> Authentication -> Sign-in method**.
2. Bật **Google** -> Sao chép chuỗi **Web client ID** (`xxxx.apps.googleusercontent.com`).
3. Mở file `app/src/main/res/values/strings.xml` và thay giá trị `google_web_client_id`:
   ```xml
   <string name="google_web_client_id">MA_WEB_CLIENT_ID_CUA_BAN.apps.googleusercontent.com</string>
   ```
4. Tải file `google-services.json` từ Firebase về và đặt vào đúng đường dẫn:
   ```
   app/google-services.json
   ```
   *(File `app/build.gradle.kts` sẽ tự động nhận diện `google-services.json` và kích hoạt plugin Google Services).*

### Bước 3: Bật Realtime Database (Đồng bộ thời gian phát nhạc <100ms)
1. Vào **Build -> Realtime Database -> Create Database** (chọn vùng `asia-southeast1` Singapore để tối ưu ping tại Việt Nam).
2. Cấu hình Rules cơ bản:
   ```json
   {
     "rules": {
       "sync_rooms": {
         "$roomId": {
           ".read": "auth != null",
           ".write": "auth != null"
         }
       }
     }
   }
   ```
