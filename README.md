# Xremote cho Android

Ứng dụng Android native (Kotlin, Jetpack Compose) điều khiển máy tính chạy Xremote từ điện thoại. Cùng giao thức với bản iOS: `xremote-ios/docs/xremote-client-protocol-v1.md`.

## Module

| Module | Nội dung |
|---|---|
| `:core` | Kotlin/JVM thuần, không phụ thuộc Android. Cổng của RemoteCore bên iOS: địa chỉ và liên kết host, mô hình JSON, tin nhắn từ host, khung nhập nhị phân, mã phím, `InputSender`, chính sách nối lại, chỉnh SDP, hình học viewport, `HostClient` (OkHttp + coroutines). |
| `:app` | Ứng dụng Android (`vn.xox.xremote.android`, minSdk 26, target 36): giao diện Compose Material 3, theme indigo sáng/tối, icon thích ứng, tiếng Anh + tiếng Việt, đổi ngôn ngữ từng ứng dụng qua AppCompat. |

## Lệnh

```bash
bash scripts/bootstrap-wrapper.sh   # chỉ cần khi thiếu gradlew (chép từ xdesk/android)
bash scripts/check.sh               # :core:test + :app:assembleDebug
bash scripts/check.sh :core:test    # chỉ chạy test của core
```

Cần JDK 17 và `ANDROID_HOME` (mặc định `/Volumes/XcodeExternal/Android/sdk`). Gradle 9.4.1 + AGP 8.13.0 (AGP 8.x không chạy với Gradle 9.6 trở lên). Bản phát hành ký bằng biến môi trường `XREMOTE_KEYSTORE_PATH`, `XREMOTE_KEYSTORE_PASSWORD`, `XREMOTE_KEY_ALIAS`; khoá không nằm trong repo.

## HTTP thuần văn bản trong LAN

Host LAN dùng `http://<IPv4 riêng>:7444` (giao thức mục 2). Android không giới hạn được cleartext theo dải IP, nên `network_security_config.xml` cho phép cleartext toàn cục và mã nguồn chặn phần còn lại: `HostLink.parse` từ chối HTTP trừ khi host thuộc 10/8, 172.16/12, 192.168/16, 169.254/16, 100.64/10 hoặc `*.local`. Hình, tiếng và điều khiển vẫn mã hóa DTLS/SRTP; chỉ mã truy cập và SDP đi trần, app phải cảnh báo người dùng.

## Quy tắc clean-room

Client này chỉ được viết từ tài liệu giao thức, `test-vectors.json` và mã RemoteCore của chính chúng ta (Swift). **Không mở, chép hay chuyển ngữ bất cứ thứ gì trong `tailremote/`** (mã TailRemote gốc, gồm cả trình xem web). Thiếu thông tin thì bổ sung vào tài liệu giao thức trước. `core/src/test/resources/test-vectors.json` là bản sao của tệp dùng cho iOS; sửa ở đó trước rồi chép sang.
