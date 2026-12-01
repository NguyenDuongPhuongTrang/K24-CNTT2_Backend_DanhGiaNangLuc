package vn.rikkei.cinemabox;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.rikkei.cinemabox.BookingTestSupport.*;

/** Test API POST /api/bookings và POST /api/bookings/{id}/cancel (4.3.1, 4.3.3, 4.3.4a). */
@SpringBootTest
@AutoConfigureMockMvc
class BookingApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    private ResultActions book(String json) throws Exception {
        return mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void datVeThanhCong_tra201_truGhe_luuVeConfirmed() throws Exception {
        long st = newShowtime(jdbc, 80_000, 10);

        book(body(CUSTOMER_STANDARD, st, 2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(CUSTOMER_STANDARD))
                .andExpect(jsonPath("$.showtimeId").value(st))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160_000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef", startsWith("PAY-")));

        assertEquals(8, seats(jdbc, st));
        assertEquals(1, bookingCount(jdbc, st));
    }

    @Test
    void khachGold_giam5PhanTram_lamTronXuong() throws Exception {
        // 99.999 x 3 = 299.997; giảm 5% = 284.997,15 -> 284.997
        long st = newShowtime(jdbc, 99_999, 10);

        book(body(CUSTOMER_GOLD, st, 3))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(284_997));
    }

    @Test
    void thieuTruong_hoacQuantityNgoaiKhoang_tra400ValidationFailed() throws Exception {
        book("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[*].field", hasItem("customerId")))
                .andExpect(jsonPath("$.details[*].field", hasItem("showtimeId")))
                .andExpect(jsonPath("$.details[*].field", hasItem("quantity")));

        long st = newShowtime(jdbc, 80_000, 10);
        for (int q : new int[]{0, 6, -1}) {
            book(body(CUSTOMER_STANDARD, st, q))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.details[*].field", hasItem("quantity")));
        }
        assertEquals(10, seats(jdbc, st));
        assertEquals(0, bookingCount(jdbc, st));
    }

    @Test
    void bodyKhongPhaiJson_tra400BadRequest_khongPhai500() throws Exception {
        book("{ day khong phai json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void khachHoacSuatChieuKhongTonTai_tra404() throws Exception {
        long st = newShowtime(jdbc, 80_000, 10);

        book(body(999_999, st, 1))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        book(body(CUSTOMER_STANDARD, 999_999, 1))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        assertEquals(10, seats(jdbc, st));
    }

    @Test
    void khongDuGhe_tra409NotEnoughSeats_khongDoiDuLieu() throws Exception {
        long st = newShowtime(jdbc, 80_000, 1);

        book(body(CUSTOMER_STANDARD, st, 2))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        assertEquals(1, seats(jdbc, st));
        assertEquals(0, bookingCount(jdbc, st));
    }

    @Test
    void datDungSoGheConLai_thanhCong_ghePhaiVeDung0() throws Exception {
        long st = newShowtime(jdbc, 80_000, 3);

        book(body(CUSTOMER_STANDARD, st, 3)).andExpect(status().isCreated());
        assertEquals(0, seats(jdbc, st));

        book(body(CUSTOMER_STANDARD, st, 1)).andExpect(status().isConflict());
        assertEquals(0, seats(jdbc, st));
    }

    /** Test bắt buộc: thanh toán bị từ chối thì dữ liệu được hoàn tác. */
    @Test
    void thanhToanBiTuChoi_tra402_hoanTacGhe_khongConVeConfirmed() throws Exception {
        // 300.000 x 4 = 1.200.000 > hạn mức 1.000.000 -> cổng từ chối
        long st = newShowtime(jdbc, 300_000, 10);

        book(body(CUSTOMER_STANDARD, st, 4))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        assertEquals(10, seats(jdbc, st), "ghế phải được hoàn lại sau khi thanh toán lỗi");
        assertEquals(0, bookingCount(jdbc, st), "không được còn bản ghi vé nào của lần đặt lỗi");
    }

    @Test
    void thanhToanBiTuChoi_khongLamHongLanDatThanhCongTruocDo() throws Exception {
        long st = newShowtime(jdbc, 300_000, 10);

        book(body(CUSTOMER_STANDARD, st, 2)).andExpect(status().isCreated()); // 600.000, được
        book(body(CUSTOMER_STANDARD, st, 4)).andExpect(status().isPaymentRequired());

        assertEquals(8, seats(jdbc, st));
        assertEquals(1, bookingCount(jdbc, st));
        assertEquals(2, confirmedTickets(jdbc, st));
    }

    @Test
    void huyVe_chuyenCancelled_traGhe_vaHuyLanHaiBiChan() throws Exception {
        long st = newShowtime(jdbc, 80_000, 10);
        book(body(CUSTOMER_STANDARD, st, 3)).andExpect(status().isCreated());
        long bookingId = jdbc.queryForObject("SELECT MAX(id) FROM bookings WHERE showtime_id = ?", Long.class, st);
        assertEquals(7, seats(jdbc, st));

        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.quantity").value(3));
        assertEquals(10, seats(jdbc, st));

        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
        assertEquals(10, seats(jdbc, st), "huỷ lần hai không được cộng ghế thêm");
    }

    @Test
    void huyVeKhongTonTai_tra404() throws Exception {
        mvc.perform(post("/api/bookings/999999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }
}
