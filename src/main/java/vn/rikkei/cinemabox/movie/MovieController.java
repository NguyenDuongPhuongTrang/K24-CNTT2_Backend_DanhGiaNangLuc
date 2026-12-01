package vn.rikkei.cinemabox.movie;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.rikkei.cinemabox.showtime.ShowtimeResponse;
import vn.rikkei.cinemabox.showtime.ShowtimeService;

import java.util.List;

/** API mẫu. Làm các endpoint khác theo đúng cách tổ chức này: controller -> service -> repository, trả DTO. */
@RestController
@RequestMapping("/api/movies")
public class MovieController {

    private final MovieService movieService;
    private final ShowtimeService showtimeService;

    public MovieController(MovieService movieService, ShowtimeService showtimeService) {
        this.movieService = movieService;
        this.showtimeService = showtimeService;
    }

    /** GET /api/movies/1 */
    @GetMapping("/{id}")
    public MovieResponse getById(@PathVariable Long id) {
        return movieService.getById(id);
    }

    /** GET /api/movies  hoặc  GET /api/movies?genre=ACTION */
    @GetMapping
    public List<MovieResponse> list(@RequestParam(required = false) String genre) {
        return movieService.list(genre);
    }

    @GetMapping("/{id}/showtimes")
    public ResponseEntity<List<ShowtimeResponse>> getShowtimes(@PathVariable Long id){
        return ResponseEntity.ok(showtimeService.getShowtimesByMovieId(id));
    }
}
