package com.cinema.movie.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.movie.dto.HallRequest;
import com.cinema.movie.dto.HallView;
import com.cinema.movie.dto.MovieRequest;
import com.cinema.movie.dto.ScreeningRequest;
import com.cinema.movie.dto.ScreeningSeatView;
import com.cinema.movie.dto.ScreeningView;
import com.cinema.movie.entity.Hall;
import com.cinema.movie.entity.HallSeat;
import com.cinema.movie.entity.Movie;
import com.cinema.movie.entity.Screening;
import com.cinema.movie.mapper.HallMapper;
import com.cinema.movie.mapper.HallSeatMapper;
import com.cinema.movie.mapper.MovieMapper;
import com.cinema.movie.mapper.ScreeningMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MovieService {

    private final MovieMapper movieMapper;
    private final HallMapper hallMapper;
    private final HallSeatMapper hallSeatMapper;
    private final ScreeningMapper screeningMapper;

    public List<Movie> listMovies(String status) {
        LambdaQueryWrapper<Movie> query = Wrappers.lambdaQuery(Movie.class).orderByAsc(Movie::getId);
        if (status != null && !status.isBlank()) {
            query.eq(Movie::getStatus, status);
        }
        return movieMapper.selectList(query);
    }

    public Movie getMovie(Long id) {
        Movie movie = movieMapper.selectById(id);
        if (movie == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "影片不存在");
        }
        return movie;
    }

    public List<ScreeningView> listScreenings(Long movieId, LocalDate date) {
        LambdaQueryWrapper<Screening> query = Wrappers.lambdaQuery(Screening.class)
                .eq(Screening::getStatus, "SCHEDULED")
                .gt(Screening::getStartTime, LocalDateTime.now())
                .orderByAsc(Screening::getStartTime);
        if (movieId != null) {
            query.eq(Screening::getMovieId, movieId);
        }
        if (date != null) {
            query.ge(Screening::getStartTime, date.atStartOfDay())
                    .lt(Screening::getStartTime, date.plusDays(1).atStartOfDay());
        }
        return toViews(screeningMapper.selectList(query));
    }

    public ScreeningView getScreening(Long id) {
        Screening screening = screeningMapper.selectById(id);
        if (screening == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "场次不存在");
        }
        return toViews(List.of(screening)).get(0);
    }

    public List<ScreeningSeatView> getSeats(Long screeningId) {
        Screening screening = screeningMapper.selectById(screeningId);
        if (screening == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "场次不存在");
        }
        List<HallSeat> seats = hallSeatMapper.selectList(Wrappers.lambdaQuery(HallSeat.class)
                .eq(HallSeat::getHallId, screening.getHallId())
                .eq(HallSeat::getEnabled, 1)
                .orderByAsc(HallSeat::getRowNo)
                .orderByAsc(HallSeat::getColNo));
        return seats.stream()
                .map(seat -> new ScreeningSeatView(
                        seat.getId(),
                        seat.getRowNo(),
                        seat.getColNo(),
                        seat.getSeatType(),
                        screening.getBasePrice()
                                .multiply(seat.getPriceMultiplier())
                                .setScale(2, RoundingMode.HALF_UP)))
                .toList();
    }

    @Transactional
    public Movie createMovie(MovieRequest request) {
        Movie movie = new Movie();
        applyMovie(movie, request);
        if (movie.getStatus() == null) {
            movie.setStatus("ON_SHELF");
        }
        movieMapper.insert(movie);
        return movie;
    }

    @Transactional
    public Movie updateMovie(Long id, MovieRequest request) {
        Movie movie = getMovie(id);
        applyMovie(movie, request);
        movieMapper.updateById(movie);
        return movie;
    }

    public List<HallView> listHalls() {
        return hallMapper.selectList(Wrappers.lambdaQuery(Hall.class).orderByAsc(Hall::getId))
                .stream()
                .map(hall -> new HallView(hall.getId(), hall.getName(), hall.getRowCount(),
                        hall.getColCount(), hall.getRowCount() * hall.getColCount()))
                .toList();
    }

    @Transactional
    public HallView createHall(HallRequest request) {
        Long exists = hallMapper.selectCount(Wrappers.lambdaQuery(Hall.class).eq(Hall::getName, request.name()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.CONFLICT, "影厅名称已存在");
        }
        Hall hall = new Hall();
        hall.setName(request.name());
        hall.setRowCount(request.rowCount());
        hall.setColCount(request.colCount());
        hallMapper.insert(hall);

        for (int row = 1; row <= request.rowCount(); row++) {
            for (int col = 1; col <= request.colCount(); col++) {
                HallSeat seat = new HallSeat();
                seat.setHallId(hall.getId());
                seat.setRowNo(row);
                seat.setColNo(col);
                seat.setSeatType("NORMAL");
                seat.setPriceMultiplier(BigDecimal.ONE);
                seat.setEnabled(1);
                hallSeatMapper.insert(seat);
            }
        }
        return new HallView(hall.getId(), hall.getName(), hall.getRowCount(), hall.getColCount(),
                hall.getRowCount() * hall.getColCount());
    }

    @Transactional
    public ScreeningView createScreening(ScreeningRequest request) {
        Movie movie = getMovie(request.movieId());
        Hall hall = hallMapper.selectById(request.hallId());
        if (hall == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "影厅不存在");
        }
        if (request.startTime().isBefore(LocalDateTime.now())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "场次开始时间必须晚于当前时间");
        }
        LocalDateTime endTime = request.startTime().plusMinutes(movie.getDurationMin());
        Long overlap = screeningMapper.selectCount(Wrappers.lambdaQuery(Screening.class)
                .eq(Screening::getHallId, request.hallId())
                .eq(Screening::getStatus, "SCHEDULED")
                .lt(Screening::getStartTime, endTime)
                .gt(Screening::getEndTime, request.startTime()));
        if (overlap != null && overlap > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该影厅在此时段已有场次");
        }
        Screening screening = new Screening();
        screening.setMovieId(request.movieId());
        screening.setHallId(request.hallId());
        screening.setStartTime(request.startTime());
        screening.setEndTime(endTime);
        screening.setBasePrice(request.basePrice());
        screening.setStatus("SCHEDULED");
        screeningMapper.insert(screening);
        return toViews(List.of(screening)).get(0);
    }

    private void applyMovie(Movie movie, MovieRequest request) {
        movie.setTitle(request.title());
        movie.setPosterUrl(request.posterUrl() == null ? "" : request.posterUrl());
        movie.setDurationMin(request.durationMin());
        movie.setDescription(request.description());
        movie.setReleaseDate(request.releaseDate());
        if (request.status() != null) {
            movie.setStatus(request.status());
        }
    }

    private List<ScreeningView> toViews(List<Screening> screenings) {
        if (screenings.isEmpty()) {
            return List.of();
        }
        Set<Long> movieIds = screenings.stream().map(Screening::getMovieId).collect(Collectors.toSet());
        Set<Long> hallIds = screenings.stream().map(Screening::getHallId).collect(Collectors.toSet());
        Map<Long, Movie> movies = movieMapper.selectBatchIds(movieIds).stream()
                .collect(Collectors.toMap(Movie::getId, Function.identity()));
        Map<Long, Hall> halls = hallMapper.selectBatchIds(hallIds).stream()
                .collect(Collectors.toMap(Hall::getId, Function.identity()));

        return screenings.stream().map(screening -> {
            Movie movie = movies.get(screening.getMovieId());
            Hall hall = halls.get(screening.getHallId());
            return new ScreeningView(
                    screening.getId(),
                    screening.getMovieId(),
                    movie == null ? "" : movie.getTitle(),
                    movie == null ? "" : movie.getPosterUrl(),
                    movie == null ? 0 : movie.getDurationMin(),
                    screening.getHallId(),
                    hall == null ? "" : hall.getName(),
                    screening.getStartTime(),
                    screening.getEndTime(),
                    screening.getBasePrice(),
                    screening.getStatus(),
                    hall == null ? 0 : hall.getRowCount() * hall.getColCount());
        }).toList();
    }
}
