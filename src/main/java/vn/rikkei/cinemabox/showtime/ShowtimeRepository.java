package vn.rikkei.cinemabox.showtime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {
    @Query("""
           SELECT ShowtimeResponse(s.id,r.name,s.startTime,s.price,s.availableSeats)
           FROM showtimes s
           JOIN s.room r
           WHERE s.movie.id = :movieId
           ORDER BY s.startTime ASC
"""
    )
    List<ShowtimeResponse> findShowtimesByMovie(@Param("movieId") Long movieId);

    /**
     * Giữ chỗ nguyên tử: kiểm tra "còn đủ ghế" và trừ ghế trong CÙNG MỘT câu UPDATE.
     * Trả 1 nếu trừ được, 0 nếu không còn đủ ghế (hoặc không có suất chiếu).
     */
    @Modifying
    @Query("UPDATE Showtime s SET s.availableSeats = s.availableSeats - :qty "
            + "WHERE s.id = :id AND s.availableSeats >= :qty")
    int reserveSeats(@Param("id") Long id, @Param("qty") int qty);

    /** Trả ghế lại cho suất chiếu (huỷ vé). */
    @Modifying
    @Query("UPDATE Showtime s SET s.availableSeats = s.availableSeats + :qty WHERE s.id = :id")
    int releaseSeats(@Param("id") Long id, @Param("qty") int qty);
}
