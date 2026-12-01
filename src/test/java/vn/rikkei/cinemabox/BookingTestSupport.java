package vn.rikkei.cinemabox;

import org.springframework.jdbc.core.JdbcTemplate;

/** Hàm dùng chung cho các test đặt vé: mỗi test tự tạo suất chiếu riêng để không ảnh hưởng nhau. */
final class BookingTestSupport {

    static final long CUSTOMER_STANDARD = 2L; // Trần Thị Bình, STANDARD
    static final long CUSTOMER_GOLD = 1L;     // Nguyễn Văn An, GOLD

    private BookingTestSupport() {
    }

    static long newShowtime(JdbcTemplate jdbc, long price, int seats) {
        jdbc.update("INSERT INTO showtimes (movie_id, room_id, start_time, price, available_seats) "
                + "VALUES (1, 1, '2026-12-31 20:00:00', ?, ?)", price, seats);
        return jdbc.queryForObject("SELECT MAX(id) FROM showtimes", Long.class);
    }

    static int seats(JdbcTemplate jdbc, long showtimeId) {
        return jdbc.queryForObject("SELECT available_seats FROM showtimes WHERE id = ?", Integer.class, showtimeId);
    }

    static int bookingCount(JdbcTemplate jdbc, long showtimeId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bookings WHERE showtime_id = ?", Integer.class, showtimeId);
    }

    static int confirmedTickets(JdbcTemplate jdbc, long showtimeId) {
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = ? AND status = 'CONFIRMED'",
                Integer.class, showtimeId);
    }

    static String body(long customerId, long showtimeId, int quantity) {
        return "{\"customerId\":" + customerId + ",\"showtimeId\":" + showtimeId + ",\"quantity\":" + quantity + "}";
    }
}
