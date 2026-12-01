package vn.rikkei.cinemabox.showtime;

import org.springframework.data.jpa.repository.JpaRepository;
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
}
