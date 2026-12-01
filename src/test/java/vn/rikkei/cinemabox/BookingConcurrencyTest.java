package vn.rikkei.cinemabox;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static vn.rikkei.cinemabox.BookingTestSupport.*;

/** Test nhiều luồng cùng đặt vé một suất chiếu (4.3.2, 4.3.4c, 4.3.4d). */
@SpringBootTest
@AutoConfigureMockMvc
class BookingConcurrencyTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    private int book(long customerId, long showtimeId, int quantity) throws Exception {
        return mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, quantity)))
                .andReturn().getResponse().getStatus();
    }

    /** Chạy các request cùng lúc (xuất phát cùng một tín hiệu), trả về mã HTTP của từng request. */
    private List<Integer> runTogether(List<Callable<Integer>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> t : tasks) {
            futures.add(pool.submit(() -> {
                start.await();
                return t.call();
            }));
        }
        start.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> f : futures) {
            codes.add(f.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();
        return codes;
    }

    private static long count(List<Integer> codes, int code) {
        return codes.stream().filter(c -> c == code).count();
    }

    @Test
    void nhieuLuongDatCungSuat_khongBanVuot_gheKhongAm() throws Exception {
        long st = newShowtime(jdbc, 50_000, 10);

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            tasks.add(() -> book(CUSTOMER_STANDARD, st, 1));
        }
        List<Integer> codes = runTogether(tasks);

        assertEquals(10, count(codes, 201), "đúng 10 vé được bán");
        assertEquals(20, count(codes, 409), "20 request còn lại bị 409");
        assertEquals(0, seats(jdbc, st));
        assertEquals(10, confirmedTickets(jdbc, st));
        assertEquals(10, bookingCount(jdbc, st));
    }

    @Test
    void conDuGhe_thiMoiRequestHopLeDeuDatDuoc() throws Exception {
        long st = newShowtime(jdbc, 50_000, 30);

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            tasks.add(() -> book(CUSTOMER_STANDARD, st, 2)); // tổng 30 ghế = đúng số ghế
        }
        List<Integer> codes = runTogether(tasks);

        assertEquals(15, count(codes, 201), "đủ ghế thì không được từ chối request nào");
        assertEquals(0, seats(jdbc, st));
        assertEquals(30, confirmedTickets(jdbc, st));
    }

    @Test
    void datDongThoiLanCaRequestBiThanhToanTuChoi_maTraVeVaDuLieuVanDung() throws Exception {
        // giá 600.000: 1 vé = 600.000 (được); 2 vé = 1.200.000 (cổng từ chối)
        long st = newShowtime(jdbc, 600_000, 10);
        int initial = seats(jdbc, st);

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            tasks.add(() -> book(CUSTOMER_STANDARD, st, 1));
        }
        for (int i = 0; i < 10; i++) {
            tasks.add(() -> book(CUSTOMER_STANDARD, st, 2));
        }
        List<Integer> codes = runTogether(tasks);

        assertEquals(10, count(codes, 201), "đúng 10 vé hợp lệ được bán");
        assertEquals(30, count(codes, 201) + count(codes, 402) + count(codes, 409),
                "chỉ được có 201, 402 hoặc 409, không có 500: " + codes);

        int confirmed = confirmedTickets(jdbc, st);
        assertEquals(10, confirmed);
        assertEquals(0, seats(jdbc, st));
        assertEquals(initial, seats(jdbc, st) + confirmed, "ghế ban đầu = ghế còn lại + vé CONFIRMED");
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = ? AND status = 'CONFIRMED' AND payment_ref IS NULL",
                Integer.class, st), "vé CONFIRMED nào cũng phải có payment_ref");
        assertTrue(seats(jdbc, st) >= 0);
    }
}
