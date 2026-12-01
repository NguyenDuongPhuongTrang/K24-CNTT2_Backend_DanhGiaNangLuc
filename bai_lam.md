# Bài làm CinemaBox – Database + Backend

Họ tên: Nguyễn Dương Phương Trang

Mã sinh viên: B24DTCN290

Lớp:K24_CNTT2

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1
- [x] I2  
- [x] I3  
- [x] Endpoint GET /api/movies/{id}/showtimes
- [x] F1  
- [x] F2  
- [x] F3  
- [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có): 
- Phần SQL có một số lỗi cú pháp và nhờ AI check lại
- Ở phần API khách hàng mới làm các phần tạo, xem, danh sách, validate, phần lỗi có làm  nhưng chưa hoàn thiện, sử dụng AI để sửa các phần Exception và sửa file GlobalExceptionHandler, nhờ AI cải thiện phần phân trang và chỉnh regex check số điện thoại

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Tôi trừ ghế bằng một câu UPDATE có điều kiện: `UPDATE showtimes SET available_seats = available_seats - :qty WHERE id = :id AND available_seats >= :qty` (`ShowtimeRepository.reserveSeats`). Việc kiểm tra "còn đủ ghế" và trừ ghế nằm trong cùng một câu lệnh nên không có khoảng hở giữa đọc và ghi như kiểu "SELECT rồi mới UPDATE". Câu UPDATE giữ khoá dòng của suất chiếu đến hết transaction, nên các request cùng một suất chiếu xếp hàng và request sau luôn thấy số ghế đã cập nhật. Vì vậy chỉ trả 409 NOT_ENOUGH_SEATS khi thật sự không còn đủ ghế, kể cả khi trước đó có request bị thanh toán từ chối (request đó rollback và trả ghế trước khi request sau chạy). Tôi chọn cách này thay cho `synchronized` vì `synchronized` chỉ đúng trong một tiến trình, còn khoá ở cơ sở dữ liệu đúng cả khi chạy nhiều bản ứng dụng. Tôi cũng thêm `CHECK (available_seats >= 0)` vào `schema.sql` để CSDL tự chặn số ghế âm nếu mã có lỗi. Kiểm chứng bằng `BookingConcurrencyTest`: 30 luồng đặt 1 vé vào suất 10 ghế cho đúng 10 kết quả 201, 20 kết quả 409, ghế còn 0; có thêm test trộn request bị thanh toán từ chối.

### Cách bạn hoàn tác khi thanh toán lỗi

`BookingService.create` chạy trong một transaction (`@Transactional`). Thứ tự: kiểm tra khách và suất chiếu, trừ ghế, gọi `PaymentGateway.charge`, rồi mới lưu vé CONFIRMED. Khi cổng ném `PaymentFailedException` (là RuntimeException), Spring tự rollback transaction: bước trừ ghế bị huỷ, chưa có bản ghi vé nào được ghi, và `GlobalExceptionHandler` trả 402 PAYMENT_FAILED. Không cần mã "cộng ghế lại" bằng tay nên không thể quên trả ghế. Kiểm chứng bằng test `thanhToanBiTuChoi_tra402_hoanTacGhe_khongConVeConfirmed`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

`BookingApiTest` (mỗi test tự tạo suất chiếu riêng):
- `datVeThanhCong_tra201_truGhe_luuVeConfirmed`: đặt hợp lệ trả 201, đúng tổng tiền, status CONFIRMED, paymentRef bắt đầu bằng PAY-, ghế giảm đúng, có 1 bản ghi vé.
- `khachGold_giam5PhanTram_lamTronXuong`: khách GOLD giảm 5% và làm tròn xuống (299.997 thành 284.997).
- `thieuTruong_hoacQuantityNgoaiKhoang_tra400ValidationFailed`: thiếu trường hoặc quantity 0, 6, -1 trả 400 VALIDATION_FAILED, details có đúng tên trường, không đổi dữ liệu.
- `bodyKhongPhaiJson_tra400BadRequest_khongPhai500`: body hỏng trả 400 BAD_REQUEST.
- `khachHoacSuatChieuKhongTonTai_tra404`: khách hoặc suất chiếu không có trả 404, ghế không đổi.
- `khongDuGhe_tra409NotEnoughSeats_khongDoiDuLieu`: đặt quá số ghế trả 409, không đổi ghế, không có vé.
- `datDungSoGheConLai_thanhCong_ghePhaiVeDung0`: đặt đúng số ghế còn lại thì được; đặt thêm bị 409; ghế không âm.
- `thanhToanBiTuChoi_tra402_hoanTacGhe_khongConVeConfirmed`: thanh toán bị từ chối trả 402 PAYMENT_FAILED, ghế được hoàn tác, không còn vé nào.
- `thanhToanBiTuChoi_khongLamHongLanDatThanhCongTruocDo`: một lần lỗi không ảnh hưởng vé đã đặt thành công trước đó.
- `huyVe_chuyenCancelled_traGhe_vaHuyLanHaiBiChan`: huỷ vé trả 200 CANCELLED, trả ghế; huỷ lần hai trả 409 INVALID_STATE, không cộng ghế thêm.
- `huyVeKhongTonTai_tra404`: huỷ vé không có trả 404.

`BookingConcurrencyTest`:
- `nhieuLuongDatCungSuat_khongBanVuot_gheKhongAm`: 30 luồng đặt 1 vé vào suất 10 ghế, đúng 10 kết quả 201 và 20 kết quả 409, ghế còn 0.
- `conDuGhe_thiMoiRequestHopLeDeuDatDuoc`: tổng số vé đặt bằng đúng số ghế thì mọi request đều được 201.
- `datDongThoiLanCaRequestBiThanhToanTuChoi_maTraVeVaDuLieuVanDung`: trộn request hợp lệ và request bị từ chối thanh toán; chỉ có 201, 402, 409 (không có 500); ghế ban đầu bằng ghế còn lại cộng vé CONFIRMED; vé CONFIRMED nào cũng có payment_ref.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Kiểm tra phần 4.2.4 (API khách hàng) | Chỉ ra `GlobalExceptionHandler` thiếu handler nên mọi lỗi đầu vào thành 500; thiếu lọc `memberLevel`; regex số điện thoại chấp nhận đầu số sai (0[0-9]) | Giữ: thêm handler cho MethodArgumentNotValidException, HttpMessageNotReadableException, BadRequestException, DuplicateResourceException và lỗi sai kiểu tham số, vì thiếu chúng thì mọi lỗi đầu vào đều rơi vào handler Exception và trả 500, trái yêu cầu 4.2.4(d). Giữ lọc memberLevel nhưng so sánh đúng chữ hoa (không toUpperCase như MovieService), vì đề yêu cầu giá trị khác STANDARD/GOLD, kể cả "gold", phải trả 400. Sửa: regex số điện thoại từ 0[0-9]{9} thành 0[35789][0-9]{8} theo đúng đề; khi áp gợi ý vào CustomerService, IDE báo "Required type: Pageable" do CustomerRepository thiếu import org.springframework.data.domain.Pageable, tôi tự thêm import.|
| 2 | Cách chống bán vượt ghế và hoàn tác khi thanh toán lỗi (4.3.1, 4.3.2) | Trừ ghế bằng UPDATE có điều kiện trong cùng transaction với việc gọi cổng thanh toán, để rollback tự trả ghế | Cách kiểm chứng: chạy `BookingConcurrencyTest` (30 luồng vào suất 10 ghế) và ghi kết quả; thử đổi sang cách "SELECT rồi UPDATE" để thấy test bắt được lỗi bán vượt |
| 3 | Viết test cho tình huống khó (4.3.3, 4.3.4) | Test hoàn tác khi thanh toán bị từ chối, test đồng thời, test trộn request lỗi | |


