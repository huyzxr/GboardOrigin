<div align="center">

<img src="docs/banner.svg" alt="GboardOrigin" width="100%" />

**Gboard thật, giao diện kính mờ, phím bo tròn**

🌐 **Tiếng Việt** · [English](README.en.md)

[Tải bản mới nhất](https://github.com/huyzxr/GboardOrigin/releases/latest)

</div>

GboardOrigin là mô-đun LSPosed đổi giao diện của Gboard. Bàn phím vẫn là Gboard của Google, nên gõ vuốt, gõ bằng giọng nói, dịch, GIF, bộ nhớ tạm, chế độ một tay và bàn phím nổi đều giữ nguyên.

## Có gì

- Nền kính bo góc, làm mờ phần phía sau bàn phím, chỉnh được độ trong suốt.
- Màu sáng và tối, theo điện thoại hoặc chọn riêng.
- Phông chữ Inter, đủ dấu tiếng Việt.
- **Kiểm tra hook thật:** mở bàn phím trong app, phần chạy bên trong Gboard sẽ tự trả lời, kèm phiên bản Gboard.
- **Nút buộc dừng Gboard** ngay trong app (cần quyền root), sau đó tự chọn lại Gboard làm bàn phím.
- Báo khi có bản mới, mỗi lần mở app.

## Cần có

- Android 12 trở lên, đã root, LSPosed hỗ trợ libxposed API 101 trở lên.
- Gboard (`com.google.android.inputmethod.latin`) đang là bàn phím chính.

## Cài đặt

1. Tải APK ở [trang phát hành](https://github.com/huyzxr/GboardOrigin/releases/latest) rồi cài.
2. Trong LSPosed, bật **GboardOrigin** với phạm vi **Gboard**.
3. Mở GboardOrigin, bấm **Buộc dừng Gboard**. Lần đầu hãy cho app quyền root trong trình quản lý root. Không cho thì app mở trang cài đặt của Gboard để bạn tự bấm Buộc dừng, sau đó chọn lại Gboard nếu điện thoại chuyển sang bàn phím khác.
4. Bấm **Kiểm tra ngay**. Khi hiện **Đã hook vào Gboard** là xong.

Tắt mô-đun trong LSPosed rồi buộc dừng Gboard thì Gboard trở về giao diện cũ.

## Cách hoạt động

Mô-đun viết các gói giao diện theo định dạng của Gboard và cho Gboard biết phải dùng gói nào. Nền kính được vẽ phía sau bàn phím. Mô-đun chỉ hook các hàm của Android, không hook hàm riêng của Gboard, vì tên các hàm đó đổi theo từng phiên bản.

Mô-đun không đọc và không gửi những gì bạn gõ. App chỉ dùng mạng để hỏi GitHub xem có bản mới không và tải ảnh đại diện của tác giả. Quyền root chỉ dùng khi bạn bấm nút buộc dừng.

## Giới hạn

- Gói giao diện làm theo Gboard 18.8.3. Bản Gboard khác có thể có chỗ chưa đúng màu.
- Máy tắt hiệu ứng làm mờ (ví dụ khi tiết kiệm pin) sẽ hiện nền màu thường.

## Tự đóng gói

```bash
./build.sh
```

Cần Android SDK (build-tools 36.0.0, platform 28 và 36; đặt `ANDROID_SDK_ROOT`), `aapt2`, Java 17 trở lên và Python 3. Chưa có khóa ký thì `build.sh` tự tạo khóa mới.

## Tác giả

[@huyzxr](https://github.com/huyzxr) · [Giấy phép MIT](LICENSE) · [Phần của bên thứ ba](NOTICE)

Màu sắc và hình dáng theo BetterUi Keyboard. Dự án này không phải của Google.
