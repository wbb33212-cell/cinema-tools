package com.cinema.movie.controller;

import com.cinema.common.api.Result;
import com.cinema.movie.dto.ScreeningView;
import com.cinema.movie.entity.Movie;
import com.cinema.movie.service.MovieService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MovieController {

    private final MovieService movieService;

    @GetMapping("/movies")
    public Result<List<Movie>> movies(@RequestParam(required = false) String status) {
        return Result.ok(movieService.listMovies(status == null ? "ON_SHELF" : status));
    }

    @GetMapping("/movies/{id}")
    public Result<Movie> movie(@PathVariable Long id) {
        return Result.ok(movieService.getMovie(id));
    }

    @GetMapping("/movies/{id}/screenings")
    public Result<List<ScreeningView>> screenings(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(movieService.listScreenings(id, date));
    }

    @GetMapping("/screenings")
    public Result<List<ScreeningView>> screeningsByDate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(movieService.listScreenings(null, date));
    }

    @GetMapping("/screenings/{id}")
    public Result<ScreeningView> screening(@PathVariable Long id) {
        return Result.ok(movieService.getScreening(id));
    }
}
