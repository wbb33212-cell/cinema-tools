package com.cinema.movie.controller;

import com.cinema.common.api.Result;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.movie.dto.HallRequest;
import com.cinema.movie.dto.HallView;
import com.cinema.movie.dto.MovieRequest;
import com.cinema.movie.dto.ScreeningRequest;
import com.cinema.movie.dto.ScreeningView;
import com.cinema.movie.entity.Movie;
import com.cinema.movie.service.MovieService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminMovieController {

    private final MovieService movieService;

    @GetMapping("/movies")
    public Result<List<Movie>> movies(@RequestHeader(value = "X-User-Role", required = false) String role) {
        requireAdmin(role);
        return Result.ok(movieService.listMovies(null));
    }

    @PostMapping("/movies")
    public Result<Movie> createMovie(@RequestHeader(value = "X-User-Role", required = false) String role,
                                     @Valid @RequestBody MovieRequest request) {
        requireAdmin(role);
        return Result.ok(movieService.createMovie(request));
    }

    @PutMapping("/movies/{id}")
    public Result<Movie> updateMovie(@RequestHeader(value = "X-User-Role", required = false) String role,
                                     @PathVariable Long id,
                                     @Valid @RequestBody MovieRequest request) {
        requireAdmin(role);
        return Result.ok(movieService.updateMovie(id, request));
    }

    @GetMapping("/halls")
    public Result<List<HallView>> halls(@RequestHeader(value = "X-User-Role", required = false) String role) {
        requireAdmin(role);
        return Result.ok(movieService.listHalls());
    }

    @PostMapping("/halls")
    public Result<HallView> createHall(@RequestHeader(value = "X-User-Role", required = false) String role,
                                       @Valid @RequestBody HallRequest request) {
        requireAdmin(role);
        return Result.ok(movieService.createHall(request));
    }

    @GetMapping("/screenings")
    public Result<List<ScreeningView>> screenings(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        requireAdmin(role);
        return Result.ok(movieService.listScreenings(null, date));
    }

    @PostMapping("/screenings")
    public Result<ScreeningView> createScreening(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @Valid @RequestBody ScreeningRequest request) {
        requireAdmin(role);
        return Result.ok(movieService.createScreening(request));
    }

    private void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
        }
    }
}
