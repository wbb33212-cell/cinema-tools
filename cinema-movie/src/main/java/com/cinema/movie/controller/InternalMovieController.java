package com.cinema.movie.controller;

import com.cinema.common.api.Result;
import com.cinema.movie.dto.ScreeningSeatView;
import com.cinema.movie.dto.ScreeningView;
import com.cinema.movie.service.MovieService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class InternalMovieController {

    private final MovieService movieService;

    @GetMapping("/screenings/{id}")
    public Result<ScreeningView> screening(@PathVariable Long id) {
        return Result.ok(movieService.getScreening(id));
    }

    @GetMapping("/screenings/{id}/seats")
    public Result<List<ScreeningSeatView>> seats(@PathVariable Long id) {
        return Result.ok(movieService.getSeats(id));
    }
}
