package vn.rikkei.cinemabox.showtime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.movie.MovieRepository;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ShowtimeService {

    private final ShowtimeRepository showtimeRepository;
    private final MovieRepository movieRepository;

    public ShowtimeService(ShowtimeRepository showtimeRepository, MovieRepository movieRepository) {
        this.showtimeRepository = showtimeRepository;
        this.movieRepository = movieRepository;
    }

    public ShowtimeResponse getById(Long id) {
        Showtime showtime = showtimeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + id));
        return ShowtimeResponse.from(showtime);
    }

    public List<ShowtimeResponse> getShowtimesByMovieId(Long movieId){
        if (!movieRepository.existsById(movieId)){
            throw new ResourceNotFoundException("Phim không tồn tại");
        }
        return showtimeRepository.findShowtimesByMovie(movieId);
    }
}
